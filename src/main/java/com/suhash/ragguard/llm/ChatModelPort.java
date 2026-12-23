package com.suhash.ragguard.llm;

import com.suhash.ragguard.domain.RetrievedChunk;
import java.util.List;

/**
 * Chat-model port. Implementations must answer only from {@code contexts}
 * and cite chunks inline as {@code [chunkId]}. The default implementation is
 * an offline extractive stub; {@link SpringAiChatModelAdapter} delegates to a
 * real Spring AI {@code ChatModel} when a provider starter is added.
 */
public interface ChatModelPort {

    String generate(String question, List<RetrievedChunk> contexts);

    String providerName();
}
