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
import java.util.Random;

/**
 * Servlet for bulk creating tuples with performance measurement
 */
@WebServlet(name = "BulkCreateTuplesServlet", urlPatterns = {"/api/bulk-create"})
public class BulkCreateTuplesServlet extends HttpServlet {
    
    private OpenFgaClient fgaClient;
    private ObjectMapper objectMapper;
    private Random random;
    
    @Override
    public void init() throws ServletException {
        super.init();
        this.fgaClient = OpenFgaClientManager.getInstance();
        this.objectMapper = new ObjectMapper();
        this.random = new Random();
    }
    
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) 
            throws ServletException, IOException {
        
        // Get count parameter (default: 20000)
        String countParam = request.getParameter("count");
        int count = countParam != null ? Integer.parseInt(countParam) : 20000;
        
        // Get chunk size parameter (default: 100)
        String chunkParam = request.getParameter("chunkSize");
        int chunkSize = chunkParam != null ? Integer.parseInt(chunkParam) : 100;
        
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        
        try {
            long startTime = System.currentTimeMillis();
            
            // Generate random tuples
            long generateStart = System.currentTimeMillis();
            List<ClientTupleKey> tuples = generateRandomTuples(count);
            long generateEnd = System.currentTimeMillis();
            
            // Write tuples in chunks (OpenFGA limit: 100 per request)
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
                    fgaClient.write(writeRequest, null).get();
                    successfulWrites += chunk.size();
                } catch (Exception e) {
                    // Skip duplicates but count them
                    if (e.getMessage().contains("already exists")) {
                        skippedDuplicates += chunk.size();
                    } else {
                        throw e;
                    }
                }
            }
            long writeEnd = System.currentTimeMillis();
            
            long totalTime = System.currentTimeMillis() - startTime;
            
            // Prepare response
            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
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
                "chunksProcessed", (count + chunkSize - 1) / chunkSize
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
    
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) 
            throws ServletException, IOException {
        
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        
        Map<String, Object> info = new HashMap<>();
        info.put("endpoint", "/api/bulk-create");
        info.put("method", "POST");
        info.put("parameters", Map.of(
            "count", "Number of tuples to create (default: 20000)",
            "chunkSize", "Chunk size for batching (default: 100)"
        ));
        info.put("example", "POST /api/bulk-create?count=20000&chunkSize=100");
        
        response.getWriter().write(objectMapper.writeValueAsString(info));
    }
    
    private List<ClientTupleKey> generateRandomTuples(int count) {
        List<ClientTupleKey> tuples = new ArrayList<>(count);
        
        // Use sequential IDs to avoid duplicates
        // Pattern: user_{i} has relation viewer on document_{i}
        for (int i = 0; i < count; i++) {
            String user = "user:bulk_user_" + i;
            String relation = "viewer";  // Use single relation to simplify
            String object = "document:bulk_doc_" + i;
            
            tuples.add(new ClientTupleKey()
                .user(user)
                .relation(relation)
                ._object(object));
        }
        
        return tuples;
    }
}
