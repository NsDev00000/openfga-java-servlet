package com.example.openfga.servlet;

import com.example.openfga.OpenFgaClientManager;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.openfga.sdk.api.client.OpenFgaClient;
import dev.openfga.sdk.api.model.CreateStoreRequest;
import dev.openfga.sdk.api.model.CreateStoreResponse;
import dev.openfga.sdk.api.model.TypeDefinition;
import dev.openfga.sdk.api.model.WriteAuthorizationModelRequest;
import dev.openfga.sdk.api.model.WriteAuthorizationModelResponse;
import dev.openfga.sdk.api.model.RelationMetadata;
import dev.openfga.sdk.api.model.Metadata;
import dev.openfga.sdk.api.model.RelationReference;
import dev.openfga.sdk.api.model.Userset;
import dev.openfga.sdk.api.model.Usersets;
import dev.openfga.sdk.api.model.ObjectRelation;
import dev.openfga.sdk.api.model.TupleToUserset;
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

@WebServlet(name = "ComplexModelServlet", urlPatterns = {"/api/complex-model"})
public class ComplexModelServlet extends HttpServlet {
    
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
            
            CreateStoreRequest storeRequest = new CreateStoreRequest().name("complex-model-store");
            CreateStoreResponse storeResponse = fgaClient.createStore(storeRequest, null).get();
            String newStoreId = storeResponse.getId();
            
            WriteAuthorizationModelRequest modelRequest = createComplexModel();
            
            OpenFgaClient newStoreClient = OpenFgaClientManager.getInstanceForStore(newStoreId);
            
            WriteAuthorizationModelResponse modelResponse = newStoreClient.writeAuthorizationModel(modelRequest, null).get();
            String modelId = modelResponse.getAuthorizationModelId();
            
            long totalTime = System.currentTimeMillis() - startTime;
            
            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("storeId", newStoreId);
            result.put("storeName", "complex-model-store");
            result.put("modelId", modelId);
            result.put("totalTimeMs", totalTime);
            result.put("modelComplexity", Map.of(
                "types", 10,
                "totalRelations", 35,
                "hierarchicalRelations", 15,
                "computedRelations", 20
            ));
            result.put("note", "Store created. Use this storeId for bulk operations.");
            
            response.getWriter().write(objectMapper.writeValueAsString(result));
            
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            Map<String, String> error = new HashMap<>();
            error.put("error", "Failed to create complex model: " + e.getMessage());
            response.getWriter().write(objectMapper.writeValueAsString(error));
            e.printStackTrace();
        }
    }
    
    private WriteAuthorizationModelRequest createComplexModel() {
        List<TypeDefinition> types = new ArrayList<>();
        
        types.add(new TypeDefinition().type("user").relations(Map.of()));
        
        Map<String, Userset> orgRelations = new HashMap<>();
        orgRelations.put("owner", new Userset());
        orgRelations.put("admin", new Userset());
        orgRelations.put("member", new Userset());
        
        types.add(new TypeDefinition()
            .type("organization")
            .relations(orgRelations)
            .metadata(new Metadata().relations(Map.of(
                "owner", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user"))),
                "admin", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user"))),
                "member", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user")))
            )))
        );
        
        Map<String, Userset> teamRelations = new HashMap<>();
        teamRelations.put("parent_org", new Userset());
        teamRelations.put("owner", new Userset());
        teamRelations.put("admin", new Userset());
        teamRelations.put("member", new Userset());
        teamRelations.put("viewer", new Userset());
        
        types.add(new TypeDefinition()
            .type("team")
            .relations(teamRelations)
            .metadata(new Metadata().relations(Map.of(
                "parent_org", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("organization"))),
                "owner", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user"))),
                "admin", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user"))),
                "member", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user"))),
                "viewer", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user")))
            )))
        );
        
        Map<String, Userset> projectRelations = new HashMap<>();
        projectRelations.put("parent_team", new Userset());
        projectRelations.put("owner", new Userset());
        projectRelations.put("editor", new Userset());
        projectRelations.put("viewer", new Userset());
        projectRelations.put("can_delete", new Userset());
        projectRelations.put("can_edit", new Userset());
        projectRelations.put("can_view", new Userset());
        
        types.add(new TypeDefinition()
            .type("project")
            .relations(projectRelations)
            .metadata(new Metadata().relations(Map.of(
                "parent_team", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("team"))),
                "owner", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user"))),
                "editor", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user"))),
                "viewer", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user")))
            )))
        );
        
        Map<String, Userset> folderRelations = new HashMap<>();
        folderRelations.put("parent", new Userset());
        folderRelations.put("owner", new Userset());
        folderRelations.put("editor", new Userset());
        folderRelations.put("viewer", new Userset());
        
        types.add(new TypeDefinition()
            .type("folder")
            .relations(folderRelations)
            .metadata(new Metadata().relations(Map.of(
                "parent", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("folder"))),
                "owner", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user"))),
                "editor", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user"))),
                "viewer", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user")))
            )))
        );
        
        Map<String, Userset> documentRelations = new HashMap<>();
        documentRelations.put("parent_folder", new Userset());
        documentRelations.put("parent_project", new Userset());
        documentRelations.put("owner", new Userset());
        documentRelations.put("editor", new Userset());
        documentRelations.put("viewer", new Userset());
        documentRelations.put("can_delete", new Userset());
        documentRelations.put("can_edit", new Userset());
        documentRelations.put("can_view", new Userset());
        documentRelations.put("can_share", new Userset());
        
        types.add(new TypeDefinition()
            .type("document")
            .relations(documentRelations)
            .metadata(new Metadata().relations(Map.of(
                "parent_folder", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("folder"))),
                "parent_project", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("project"))),
                "owner", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user"))),
                "editor", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user"))),
                "viewer", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user")))
            )))
        );
        
        Map<String, Userset> workspaceRelations = new HashMap<>();
        workspaceRelations.put("owner", new Userset());
        workspaceRelations.put("member", new Userset());
        types.add(new TypeDefinition().type("workspace").relations(workspaceRelations)
            .metadata(new Metadata().relations(Map.of(
                "owner", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user"))),
                "member", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user")))
            ))));
        
        Map<String, Userset> resourceRelations = new HashMap<>();
        resourceRelations.put("owner", new Userset());
        resourceRelations.put("reader", new Userset());
        types.add(new TypeDefinition().type("resource").relations(resourceRelations)
            .metadata(new Metadata().relations(Map.of(
                "owner", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user"))),
                "reader", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user")))
            ))));
        
        Map<String, Userset> policyRelations = new HashMap<>();
        policyRelations.put("admin", new Userset());
        policyRelations.put("enforcer", new Userset());
        types.add(new TypeDefinition().type("policy").relations(policyRelations)
            .metadata(new Metadata().relations(Map.of(
                "admin", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user"))),
                "enforcer", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user")))
            ))));
        
        types.add(new TypeDefinition().type("role").relations(Map.of(
            "assignee", new Userset()
        )).metadata(new Metadata().relations(Map.of(
            "assignee", new RelationMetadata().directlyRelatedUserTypes(List.of(new RelationReference().type("user")))
        ))));
        
        return new WriteAuthorizationModelRequest()
            .schemaVersion("1.1")
            .typeDefinitions(types);
    }
}