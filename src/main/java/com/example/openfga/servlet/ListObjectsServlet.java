package com.example.openfga.servlet;

import com.example.openfga.OpenFgaClientManager;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.openfga.sdk.api.client.OpenFgaClient;
import dev.openfga.sdk.api.client.model.ClientListObjectsRequest;
import dev.openfga.sdk.api.model.ListObjectsResponse;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Servlet for listing objects a user has access to
 */
@WebServlet(name = "ListObjectsServlet", urlPatterns = {"/api/list-objects"})
public class ListObjectsServlet extends HttpServlet {
    
    private OpenFgaClient fgaClient;
    private ObjectMapper objectMapper;
    
    @Override
    public void init() throws ServletException {
        super.init();
        this.fgaClient = OpenFgaClientManager.getInstance();
        this.objectMapper = new ObjectMapper();
    }
    
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) 
            throws ServletException, IOException {
        
        // Get query parameters
        String user = request.getParameter("user");
        String relation = request.getParameter("relation");
        String type = request.getParameter("type");
        
        // Validate parameters
        if (user == null || relation == null || type == null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.setContentType("application/json");
            Map<String, String> error = new HashMap<>();
            error.put("error", "Missing required parameters: user, relation, type");
            response.getWriter().write(objectMapper.writeValueAsString(error));
            return;
        }
        
        try {
            // Create list objects request
            ClientListObjectsRequest listRequest = new ClientListObjectsRequest()
                .user(user)
                .relation(relation)
                .type(type);
            
            // Execute list objects
            ListObjectsResponse listResponse = fgaClient.listObjects(listRequest, null).get();
            
            // Prepare response
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            
            Map<String, Object> result = new HashMap<>();
            result.put("user", user);
            result.put("relation", relation);
            result.put("type", type);
            result.put("objects", listResponse.getObjects());
            
            response.getWriter().write(objectMapper.writeValueAsString(result));
            
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.setContentType("application/json");
            Map<String, String> error = new HashMap<>();
            error.put("error", "Failed to list objects: " + e.getMessage());
            response.getWriter().write(objectMapper.writeValueAsString(error));
            e.printStackTrace();
        }
    }
}
