package com.agentforge.engine.memory;

import com.agentforge.sdk.EpisodicEntry;
import com.agentforge.sdk.SemanticEntry;

import java.util.List;
import java.util.Optional;

public interface MemoryManager {
    void storeWorking(String sessionId, String key, Object value);
    Optional<Object> getWorking(String sessionId, String key);
    void storeEpisodic(EpisodicEntry entry);
    List<EpisodicEntry> searchEpisodic(String query, int topK);
    void storeSemantic(SemanticEntry entry);
    List<SemanticEntry> searchSemantic(String query, int topK, double threshold);
    String getType();
}
