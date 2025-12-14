package com.example.openfga.servlet;

import com.example.openfga.OpenFgaClientManager;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.openfga.sdk.api.client.OpenFgaClient;
import dev.openfga.sdk.api.client.model.ClientReadRequest;
import dev.openfga.sdk.api.client.model.ClientTupleKeyWithoutCondition;
import dev.openfga.sdk.api.client.model.ClientWriteRequest;
import dev.openfga.sdk.api.model.ReadResponse;
import dev.openfga.sdk.api.model.Tuple;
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
 * Servlet for bulk deleting tuples
 */
@WebServlet(name = "BulkDeleteTuplesServlet", urlPatterns = {"/api/bulk-delete"})
public class BulkDeleteTuplesServlet extends HttpServlet {
    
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
        
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        
        try {
            long startTime = System.currentTimeMillis();
            
            // Read all tuples
            long readStart = System.currentTimeMillis();
            List<ClientTupleKeyWithoutCondition> tuplesToDelete = new ArrayList<>();
            String continuationToken = null;
            int totalRead = 0;
            
            do {
                ClientReadRequest readRequest = new ClientReadRequest();
                
                ReadResponse readResponse = fgaClient.read(readRequest, null).get();
                
                for (Tuple tuple : readResponse.getTuples()) {
                    tuplesToDelete.add(new ClientTupleKeyWithoutCondition()
                        .user(tuple.getKey().getUser())
                        .relation(tuple.getKey().getRelation())
                        ._object(tuple.getKey().getObject()));
                    totalRead++;
                }
                
                continuationToken = readResponse.getContinuationToken();
            } while (continuationToken != null && !continuationToken.isEmpty());
            
            long readEnd = System.currentTimeMillis();
            
            // Delete tuples in chunks (OpenFGA limit: 100 per request)
            long deleteStart = System.currentTimeMillis();
            if (!tuplesToDelete.isEmpty()) {
                int chunkSize = 100;
                int chunks = (tuplesToDelete.size() + chunkSize - 1) / chunkSize;
                
                for (int i = 0; i < chunks; i++) {
                    int fromIndex = i * chunkSize;
                    int toIndex = Math.min((i + 1) * chunkSize, tuplesToDelete.size());
                    List<ClientTupleKeyWithoutCondition> chunk = tuplesToDelete.subList(fromIndex, toIndex);
                    
                    ClientWriteRequest deleteRequest = new ClientWriteRequest().deletes(chunk);
                    fgaClient.write(deleteRequest, null).get();
                }
            }
            long deleteEnd = System.currentTimeMillis();
            
            long totalTime = System.currentTimeMillis() - startTime;
            
            // Prepare response
            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("tuplesDeleted", totalRead);
            result.put("timing", Map.of(
                "readTimeMs", readEnd - readStart,
                "deleteTimeMs", deleteEnd - deleteStart,
                "totalTimeMs", totalTime
            ));
            
            response.getWriter().write(objectMapper.writeValueAsString(result));
            
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            Map<String, String> error = new HashMap<>();
            error.put("error", "Failed to delete tuples: " + e.getMessage());
            response.getWriter().write(objectMapper.writeValueAsString(error));
            e.printStackTrace();
        }
    }
}
