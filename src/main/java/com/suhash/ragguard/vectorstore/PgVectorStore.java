package com.suhash.ragguard.vectorstore;

import com.suhash.ragguard.config.RagProperties;
import com.suhash.ragguard.domain.DocumentChunk;
import com.suhash.ragguard.domain.RetrievedChunk;
import jakarta.annotation.PostConstruct;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Postgres + pgvector store, active only under the {@code pgvector} profile
 * (see docker-compose.yml). Plain JDBC on purpose: the default profile then
 * needs no DataSource autoconfiguration and no database at all.
 *
 * <p>Embeddings are the 512-dim hashing vectors from
 * {@link com.suhash.ragguard.embedding.HashingTextEmbedder}; if you swap in a
 * real embedding model, change the {@code vector(512)} dimension to match.
 */
@Component
@Profile("pgvector")
public class PgVectorStore implements VectorStorePort {

    private final RagProperties.PgVector config;

    public PgVectorStore(RagProperties properties) {
        this.config = properties.pgvector();
    }

    @PostConstruct
    void initSchema() {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE EXTENSION IF NOT EXISTS vector");
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS rag_chunks (
                        chunk_id    TEXT PRIMARY KEY,
                        document_id TEXT NOT NULL,
                        title       TEXT NOT NULL,
                        ordinal     INT  NOT NULL,
                        content     TEXT NOT NULL,
                        embedding   vector(512) NOT NULL
                    )""");
            statement.execute("""
                    CREATE INDEX IF NOT EXISTS rag_chunks_embedding_idx
                    ON rag_chunks USING hnsw (embedding vector_cosine_ops)""");
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to initialise pgvector schema", e);
        }
    }

    @Override
    public void upsert(DocumentChunk chunk, float[] embedding) {
        String sql = """
                INSERT INTO rag_chunks (chunk_id, document_id, title, ordinal, content, embedding)
                VALUES (?, ?, ?, ?, ?, ?::vector)
                ON CONFLICT (chunk_id) DO UPDATE SET
                    document_id = EXCLUDED.document_id,
                    title = EXCLUDED.title,
                    ordinal = EXCLUDED.ordinal,
                    content = EXCLUDED.content,
                    embedding = EXCLUDED.embedding""";
        try (Connection connection = connect(); PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, chunk.id());
            ps.setString(2, chunk.documentId());
            ps.setString(3, chunk.title());
            ps.setInt(4, chunk.ordinal());
            ps.setString(5, chunk.text());
            ps.setString(6, toVectorLiteral(embedding));
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("pgvector upsert failed for chunk " + chunk.id(), e);
        }
    }

    @Override
    public List<RetrievedChunk> search(float[] queryEmbedding, int topK) {
        // pgvector cosine distance operator is <=>; similarity = 1 - distance.
        String sql = """
                SELECT chunk_id, document_id, title, ordinal, content,
                       1 - (embedding <=> ?::vector) AS score
                FROM rag_chunks
                ORDER BY embedding <=> ?::vector
                LIMIT ?""";
        List<RetrievedChunk> results = new ArrayList<>();
        try (Connection connection = connect(); PreparedStatement ps = connection.prepareStatement(sql)) {
            String literal = toVectorLiteral(queryEmbedding);
            ps.setString(1, literal);
            ps.setString(2, literal);
            ps.setInt(3, Math.max(0, topK));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    DocumentChunk chunk = new DocumentChunk(
                            rs.getString("chunk_id"),
                            rs.getString("document_id"),
                            rs.getString("title"),
                            rs.getInt("ordinal"),
                            rs.getString("content"),
                            Map.of());
                    results.add(new RetrievedChunk(chunk, rs.getDouble("score")));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("pgvector search failed", e);
        }
        return results;
    }

    @Override
    public long count() {
        try (Connection connection = connect();
             Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM rag_chunks")) {
            return rs.next() ? rs.getLong(1) : 0L;
        } catch (SQLException e) {
            throw new IllegalStateException("pgvector count failed", e);
        }
    }

    @Override
    public void clear() {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("TRUNCATE TABLE rag_chunks");
        } catch (SQLException e) {
            throw new IllegalStateException("pgvector clear failed", e);
        }
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(config.url(), config.username(), config.password());
    }

    static String toVectorLiteral(float[] embedding) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < embedding.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(embedding[i]);
        }
        return sb.append(']').toString();
    }
}
