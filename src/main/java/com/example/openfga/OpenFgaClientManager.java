package com.example.openfga;

import dev.openfga.sdk.api.client.OpenFgaClient;
import dev.openfga.sdk.api.configuration.ClientConfiguration;
import io.github.cdimascio.dotenv.Dotenv;

/**
 * Manages the OpenFGA client instance as a singleton
 */
public class OpenFgaClientManager {
    private static OpenFgaClient instance;
    private static String currentStoreId;
    private static String apiUrl;
    private static Dotenv dotenv;
    
    static {
        // Load environment variables from .env file or system environment
        try {
            dotenv = Dotenv.configure()
                .ignoreIfMissing() // Don't fail if .env file is missing
                .load();
        } catch (Exception e) {
            System.out.println("No .env file found, using system environment variables");
            dotenv = null;
        }
        
        // Get configuration from environment or use defaults
        apiUrl = getEnv("OPENFGA_API_URL", "http://localhost:8080");
        currentStoreId = getEnv("OPENFGA_STORE_ID", "01KCB4Y0D4QHNP11KQPDX35ZE3");
        
        System.out.println("OpenFGA Configuration:");
        System.out.println("  API URL: " + apiUrl);
        System.out.println("  Store ID: " + currentStoreId);
    }
    
    private OpenFgaClientManager() {
        // Private constructor to prevent instantiation
    }
    
    private static String getEnv(String key, String defaultValue) {
        // Try .env file first, then system environment, then default
        if (dotenv != null) {
            String value = dotenv.get(key);
            if (value != null) {
                return value;
            }
        }
        
        String systemValue = System.getenv(key);
        if (systemValue != null) {
            return systemValue;
        }
        
        return defaultValue;
    }
    
    public static synchronized OpenFgaClient getInstance() {
        if (instance == null) {
            try {
                // Configure the OpenFGA client
                ClientConfiguration config = new ClientConfiguration()
                    .apiUrl(apiUrl)
                    .storeId(currentStoreId);
                
                instance = new OpenFgaClient(config);
                System.out.println("OpenFGA client initialized successfully");
            } catch (Exception e) {
                System.err.println("Failed to initialize OpenFGA client: " + e.getMessage());
                e.printStackTrace();
                throw new RuntimeException("Failed to initialize OpenFGA client", e);
            }
        }
        return instance;
    }
    
    public static synchronized OpenFgaClient getInstanceForStore(String storeId) {
        try {
            ClientConfiguration config = new ClientConfiguration()
                .apiUrl(apiUrl)
                .storeId(storeId);
            
            return new OpenFgaClient(config);
        } catch (Exception e) {
            throw new RuntimeException("Failed to create OpenFGA client for store: " + storeId, e);
        }
    }
    
    public static String getCurrentStoreId() {
        return currentStoreId;
    }
    
    public static String getApiUrl() {
        return apiUrl;
    }
}
