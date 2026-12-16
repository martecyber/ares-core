package com.martecyber.ares.findings;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ScoreUpdateRequestTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void omittedAndExplicitNullLeafNodeAreDifferent() throws Exception {
        assertNull(mapper.readValue("{\"score\":5}", ScoreUpdateRequest.class).ssvcLeafNodeId());
        var cleared = mapper.readValue("{\"ssvcLeafNodeId\":null}", ScoreUpdateRequest.class).ssvcLeafNodeId();
        assertNotNull(cleared);
        assertTrue(cleared.isNull());
        assertEquals(7, mapper.readValue("{\"ssvcLeafNodeId\":\"7\"}", ScoreUpdateRequest.class).ssvcLeafNodeId().asLong());
    }
}
