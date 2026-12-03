package com.hireready.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** In-memory state for one interview-prep session. */
public class Session {
    public final String resumeText;
    public final List<String> chunks;
    public final float[][] embeddings;

    public volatile String targetRole;
    public volatile JsonNode analysis;
    public volatile List<ObjectNode> questions = new ArrayList<>();
    /** question_id -> evaluation, in the order answers were evaluated. */
    public final Map<String, ObjectNode> evaluations = Collections.synchronizedMap(new LinkedHashMap<>());

    public Session(String resumeText, List<String> chunks, float[][] embeddings) {
        this.resumeText = resumeText;
        this.chunks = chunks;
        this.embeddings = embeddings;
    }
}
