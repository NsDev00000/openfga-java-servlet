package com.example.openfga.servlet;

import com.example.openfga.OpenFgaClientManager;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.openfga.sdk.api.client.OpenFgaClient;
import dev.openfga.sdk.api.client.model.ClientCheckRequest;
import dev.openfga.sdk.api.model.CheckResponse;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Servlet for checking permissions using OpenFGA
 */
@WebServlet(name = "CheckPermissionServlet", urlPatterns = {"/api/check"})
public class CheckPermissionServlet extends HttpServlet {
    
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
        String object = request.getParameter("object");
        
        // Validate parameters
        if (user == null || relation == null || object == null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.setContentType("application/json");
            Map<String, String> error = new HashMap<>();
            error.put("error", "Missing required parameters: user, relation, object");
            response.getWriter().write(objectMapper.writeValueAsString(error));
            return;
        }
        
        try {
            // Create check request
            ClientCheckRequest checkRequest = new ClientCheckRequest()
                .user(user)
                .relation(relation)
                ._object(object);
            
            // Execute check
            CheckResponse checkResponse = fgaClient.check(checkRequest, null).get();
            
            // Prepare response
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            
            Map<String, Object> result = new HashMap<>();
            result.put("allowed", checkResponse.getAllowed());
            result.put("user", user);
            result.put("relation", relation);
            result.put("object", object);
            
            response.getWriter().write(objectMapper.writeValueAsString(result));
            
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.setContentType("application/json");
            Map<String, String> error = new HashMap<>();
            error.put("error", "Failed to check permission: " + e.getMessage());
            response.getWriter().write(objectMapper.writeValueAsString(error));
            e.printStackTrace();
        }
    }
}
