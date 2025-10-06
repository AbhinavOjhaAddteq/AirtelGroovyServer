package com.airtel.groovyrunner.service;

import com.airtel.groovyrunner.config.JiraConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.hc.client5.http.classic.methods.HttpDelete;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.classic.methods.HttpPut;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Service
@RequiredArgsConstructor
@Slf4j
public class ApiService {
    
    private final JiraConfig jiraConfig;
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    private String getAuthHeader() {
        String credentials = jiraConfig.getUsername() + ":" + jiraConfig.getApiToken();
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }
    
    public JsonNode executeGet(String endpoint) throws Exception {
        String url = jiraConfig.getBaseUrl() + "/rest/api/3/" + endpoint;
        
        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpGet request = new HttpGet(url);
            request.setHeader("Authorization", getAuthHeader());
            request.setHeader("Accept", "application/json");
            
            return client.execute(request, response -> {
                String responseBody = new String(response.getEntity().getContent().readAllBytes());
                if (response.getCode() >= 200 && response.getCode() < 300) {
                    return objectMapper.readTree(responseBody);
                } else {
                    throw new RuntimeException("HTTP " + response.getCode() + ": " + responseBody);
                }
            });
        }
    }
    
    public JsonNode executePost(String endpoint, Object requestBody) throws Exception {
        String url = jiraConfig.getBaseUrl() + "/rest/api/3/" + endpoint;
        
        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpPost request = new HttpPost(url);
            request.setHeader("Authorization", getAuthHeader());
            request.setHeader("Content-Type", "application/json");
            request.setHeader("Accept", "application/json");
            
            if (requestBody != null) {
                String jsonBody = objectMapper.writeValueAsString(requestBody);
                request.setEntity(new StringEntity(jsonBody, ContentType.APPLICATION_JSON));
            }
            
            return client.execute(request, response -> {

                String responseBody = "";

                if (response.getEntity() != null && response.getEntity().getContent() != null) {
                    responseBody = new String(response.getEntity().getContent().readAllBytes());
                }

                if (response.getCode() >= 200 && response.getCode() < 300) {
                    return responseBody.isEmpty() ? objectMapper.createObjectNode() : objectMapper.readTree(responseBody);
                } else {
                    throw new RuntimeException("HTTP " + response.getCode() + ": " + responseBody);
                }
            });
        }
    }
    
    public JsonNode executePut(String endpoint, Object requestBody) throws Exception {
        String url = jiraConfig.getBaseUrl() + "/rest/api/3/" + endpoint;
        
        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpPut request = new HttpPut(url);
            request.setHeader("Authorization", getAuthHeader());
            request.setHeader("Content-Type", "application/json");
            request.setHeader("Accept", "application/json");
            
            if (requestBody != null) {
                String jsonBody = objectMapper.writeValueAsString(requestBody);
                request.setEntity(new StringEntity(jsonBody, ContentType.APPLICATION_JSON));
            }
            
            return client.execute(request, response -> {
                String responseBody = "";

                if (response.getEntity() != null && response.getEntity().getContent() != null) {
                    responseBody = new String(response.getEntity().getContent().readAllBytes());
                }

                if (response.getCode() >= 200 && response.getCode() < 300) {
                    return responseBody.isEmpty() ? objectMapper.createObjectNode() : objectMapper.readTree(responseBody);
                } else {
                    throw new RuntimeException("HTTP " + response.getCode() + ": " + responseBody);
                }
            });
        }
    }
    
    public boolean executeDelete(String endpoint) throws Exception {
        String url = jiraConfig.getBaseUrl() + "/rest/api/3/" + endpoint;
        
        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpDelete request = new HttpDelete(url);
            request.setHeader("Authorization", getAuthHeader());
            
            return client.execute(request, response -> response.getCode() >= 200 && response.getCode() < 300);
        }
    }
}