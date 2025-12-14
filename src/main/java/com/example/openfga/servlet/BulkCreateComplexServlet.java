package com.example.openfga.servlet;

import com.example.openfga.OpenFgaClientManager;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.openfga.sdk.api.client.OpenFgaClient;
import dev.openfga.sdk.api.client.model.ClientTupleKey;
import dev.openfga.sdk.api.client.model.ClientWriteRequest;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Servlet for creating tuples in a specific store with complex model
 */
@WebServlet(name = "BulkCreateComplexServlet", urlPatterns = {"/api/bulk-create-complex"})
public class BulkCreateComplexServlet extends HttpServlet {
    
    private OpenFgaClient fgaClient;
    private ObjectMapper objectMapper;
    
    @Override
    public void init() throws ServletException {
        super.init();
        this.fgaClient = OpenFgaClientManager.getInstance();
        this.objectMapper = new ObjectMapper();
    }
    
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) 
            throws ServletException, IOException {
        
        String targetStoreId = request.getParameter("storeId");
        String countParam = request.getParameter("count");
        String chunkParam = request.getParameter("chunkSize");
        
        if (targetStoreId == null || targetStoreId.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.setContentType("application/json");
            Map<String, String> error = new HashMap<>();
            error.put("error", "storeId parameter is required");
            response.getWriter().write(objectMapper.writeValueAsString(error));
            return;
        }
        
        int count = countParam != null ? Integer.parseInt(countParam) : 100000;
        int chunkSize = chunkParam != null ? Integer.parseInt(chunkParam) : 100;
        
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        
        try {
            long startTime = System.currentTimeMillis();
            
            // Create client for target store
            OpenFgaClient targetClient = OpenFgaClientManager.getInstanceForStore(targetStoreId);
            
            // Generate complex tuples
            long generateStart = System.currentTimeMillis();
            List<ClientTupleKey> tuples = generateComplexTuples(count);
            long generateEnd = System.currentTimeMillis();
            
            // Write tuples in chunks
            long writeStart = System.currentTimeMillis();
            int chunks = (tuples.size() + chunkSize - 1) / chunkSize;
            int successfulWrites = 0;
            int skippedDuplicates = 0;
            
            for (int i = 0; i < chunks; i++) {
                int fromIndex = i * chunkSize;
                int toIndex = Math.min((i + 1) * chunkSize, tuples.size());
                List<ClientTupleKey> chunk = tuples.subList(fromIndex, toIndex);
                
                try {
                    ClientWriteRequest writeRequest = new ClientWriteRequest().writes(chunk);
                    targetClient.write(writeRequest, null).get();
                    successfulWrites += chunk.size();
                } catch (Exception e) {
                    if (e.getMessage().contains("already exists")) {
                        skippedDuplicates += chunk.size();
                    } else {
                        throw e;
                    }
                }
                
                // Progress reporting every 10 chunks
                if (i % 10 == 0 && i > 0) {
                    System.out.println("Progress: " + successfulWrites + " / " + count + " tuples written");
                }
            }
            long writeEnd = System.currentTimeMillis();
            
            long totalTime = System.currentTimeMillis() - startTime;
            
            // Prepare response
            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("storeId", targetStoreId);
            result.put("tuplesCreated", successfulWrites);
            result.put("tuplesRequested", count);
            result.put("duplicatesSkipped", skippedDuplicates);
            result.put("chunkSize", chunkSize);
            result.put("timing", Map.of(
                "generateTimeMs", generateEnd - generateStart,
                "writeTimeMs", writeEnd - writeStart,
                "totalTimeMs", totalTime,
                "avgTimePerTupleMs", successfulWrites > 0 ? (double) totalTime / successfulWrites : 0
            ));
            result.put("throughput", Map.of(
                "tuplesPerSecond", successfulWrites > 0 ? (successfulWrites * 1000.0) / totalTime : 0,
                "chunksProcessed", chunks
            ));
            
            response.getWriter().write(objectMapper.writeValueAsString(result));
            
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            Map<String, String> error = new HashMap<>();
            error.put("error", "Failed to create tuples: " + e.getMessage());
            error.put("type", e.getClass().getSimpleName());
            response.getWriter().write(objectMapper.writeValueAsString(error));
            e.printStackTrace();
        }
    }
    
    private List<ClientTupleKey> generateComplexTuples(int count) {
        List<ClientTupleKey> tuples = new ArrayList<>(count);
        
        // Generate hierarchical tuples for complex model
        int usersCount = count / 10;  // 10% users
        int orgsCount = usersCount / 10;
        int teamsCount = usersCount / 5;
        int projectsCount = usersCount / 2;
        int documentsCount = count - usersCount - orgsCount - teamsCount - projectsCount;
        
        int idx = 0;
        
        // Organization memberships
        for (int i = 0; i < orgsCount; i++) {
            tuples.add(new ClientTupleKey()
                .user("user:cuser_" + (i % usersCount))
                .relation("member")
                ._object("organization:org_" + i));
            idx++;
        }
        
        // Team memberships (with parent org)
        for (int i = 0; i < teamsCount; i++) {
            tuples.add(new ClientTupleKey()
                .user("organization:org_" + (i % orgsCount))
                .relation("parent_org")
                ._object("team:team_" + i));
            tuples.add(new ClientTupleKey()
                .user("user:cuser_" + (i % usersCount))
                .relation("member")
                ._object("team:team_" + i));
            idx += 2;
        }
        
        // Project permissions
        for (int i = 0; i < projectsCount; i++) {
            tuples.add(new ClientTupleKey()
                .user("team:team_" + (i % teamsCount))
                .relation("parent_team")
                ._object("project:proj_" + i));
            tuples.add(new ClientTupleKey()
                .user("user:cuser_" + (i % usersCount))
                .relation("viewer")
                ._object("project:proj_" + i));
            idx += 2;
        }
        
        // Document permissions (fill remaining)
        while (idx < count) {
            int docIdx = idx - (orgsCount + teamsCount * 2 + projectsCount * 2);
            tuples.add(new ClientTupleKey()
                .user("user:cuser_" + (docIdx % usersCount))
                .relation("viewer")
                ._object("document:cdoc_" + docIdx));
            idx++;
        }
        
        return tuples;
    }
}
