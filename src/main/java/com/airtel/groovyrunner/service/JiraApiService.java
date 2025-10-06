package com.airtel.groovyrunner.service;

import com.airtel.groovyrunner.config.JiraConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.hc.client5.http.auth.AuthScope;
import org.apache.hc.client5.http.auth.UsernamePasswordCredentials;
import org.apache.hc.client5.http.classic.methods.*;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.DefaultHttpRequestRetryStrategy;
import org.apache.hc.client5.http.impl.auth.BasicCredentialsProvider;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClientBuilder;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.HttpHost;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.util.TimeValue;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class JiraApiService {

    private final JiraConfig jiraConfig;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${proxy.enabled:false}")
    private boolean proxyEnabled;

    @Value("${proxy.host:}")
    private String proxyHost;

    @Value("${proxy.port:8080}")
    private int proxyPort;

    @Value("${proxy.username:}")
    private String proxyUsername;

    @Value("${proxy.password:}")
    private String proxyPassword;

    @Value("${http.timeout.connection:30000}")
    private int connectionTimeout;

    @Value("${http.timeout.socket:60000}")
    private int socketTimeout;

    @Value("${http.timeout.request:30000}")
    private int requestTimeout;

    private String getAuthHeader() {
        String credentials = jiraConfig.getUsername() + ":" + jiraConfig.getApiToken();
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }

    private CloseableHttpClient createHttpClient() {
        RequestConfig requestConfig = RequestConfig.custom()
                .setConnectionRequestTimeout(requestTimeout, TimeUnit.MILLISECONDS)
                .setConnectTimeout(connectionTimeout, TimeUnit.MILLISECONDS)
                .setResponseTimeout(socketTimeout, TimeUnit.MILLISECONDS)
                .build();

        HttpClientBuilder clientBuilder = HttpClients.custom()
                .setDefaultRequestConfig(requestConfig)
                .setRetryStrategy(new DefaultHttpRequestRetryStrategy(
                        3, // max retries
                        TimeValue.ofSeconds(1) // retry interval
                ));

        // Configure proxy if enabled
        if (proxyEnabled && proxyHost != null && !proxyHost.isEmpty()) {
            log.info("Configuring HTTP client with proxy: {}:{}", proxyHost, proxyPort);

            HttpHost proxy = new HttpHost(proxyHost, proxyPort);
            clientBuilder.setProxy(proxy);

            // Configure proxy authentication if credentials are provided
            if (proxyUsername != null && !proxyUsername.isEmpty()) {
                BasicCredentialsProvider credsProvider = new BasicCredentialsProvider();
                credsProvider.setCredentials(
                        new AuthScope(proxyHost, proxyPort),
                        new UsernamePasswordCredentials(proxyUsername, proxyPassword.toCharArray())
                );
                clientBuilder.setDefaultCredentialsProvider(credsProvider);
                log.info("Proxy authentication configured for user: {}", proxyUsername);
            }
        }

        return clientBuilder.build();
    }

    public JsonNode executeGet(String endpoint) throws Exception {
        String url = jiraConfig.getBaseUrl() + "/rest/api/3/" + endpoint;

        try (CloseableHttpClient client = createHttpClient()) {
            HttpGet request = new HttpGet(url);
            request.setHeader("Authorization", getAuthHeader());
            request.setHeader("Accept", "application/json");
            request.setHeader("User-Agent", "GroovyScriptRunner/1.0");

            log.debug("Executing GET request to: {}", url);

            return client.execute(request, response -> {
                String responseBody = new String(response.getEntity().getContent().readAllBytes());
                int statusCode = response.getCode();

                log.debug("Response status: {} for URL: {}", statusCode, url);

                if (statusCode >= 200 && statusCode < 300) {
                    return responseBody.isEmpty() ? objectMapper.createObjectNode() : objectMapper.readTree(responseBody);
                } else {
                    log.error("HTTP {} response for GET {}: {}", statusCode, url, responseBody);
                    throw new RuntimeException("HTTP " + statusCode + ": " + responseBody);
                }
            });
        } catch (SocketTimeoutException e) {
            log.error("Socket timeout while connecting to Jira URL {}: {}", url, e.getMessage());
            throw new RuntimeException("Connection timeout - check proxy settings and network connectivity: " + e.getMessage(), e);
        } catch (ConnectException e) {
            log.error("Connection failed to Jira URL {}: {}", url, e.getMessage());
            throw new RuntimeException("Connection failed - verify Jira URL and proxy configuration: " + e.getMessage(), e);
        } catch (Exception e) {
            log.error("Unexpected error during GET request to {}: {}", url, e.getMessage(), e);
            throw new RuntimeException("Failed to execute GET request: " + e.getMessage(), e);
        }
    }

    public JsonNode executePost(String endpoint, Object requestBody) throws Exception {
        String url = jiraConfig.getBaseUrl() + "/rest/api/3/" + endpoint;

        try (CloseableHttpClient client = createHttpClient()) {
            HttpPost request = new HttpPost(url);
            request.setHeader("Authorization", getAuthHeader());
            request.setHeader("Content-Type", "application/json");
            request.setHeader("Accept", "application/json");
            request.setHeader("User-Agent", "GroovyScriptRunner/1.0");

            if (requestBody != null) {
                String jsonBody = objectMapper.writeValueAsString(requestBody);
                request.setEntity(new StringEntity(jsonBody, ContentType.APPLICATION_JSON));
                log.debug("POST body for {}: {}", url, jsonBody);
            }

            log.debug("Executing POST request to: {}", url);

            return client.execute(request, response -> {
                String responseBody = new String(response.getEntity().getContent().readAllBytes());
                int statusCode = response.getCode();

                log.debug("Response status: {} for POST {}", statusCode, url);

                if (statusCode >= 200 && statusCode < 300) {
                    return responseBody.isEmpty() ? objectMapper.createObjectNode() : objectMapper.readTree(responseBody);
                } else {
                    log.error("HTTP {} response for POST {}: {}", statusCode, url, responseBody);
                    throw new RuntimeException("HTTP " + statusCode + ": " + responseBody);
                }
            });
        } catch (SocketTimeoutException e) {
            log.error("Socket timeout while connecting to Jira URL {}: {}", url, e.getMessage());
            throw new RuntimeException("Connection timeout - check proxy settings and network connectivity: " + e.getMessage(), e);
        } catch (ConnectException e) {
            log.error("Connection failed to Jira URL {}: {}", url, e.getMessage());
            throw new RuntimeException("Connection failed - verify Jira URL and proxy configuration: " + e.getMessage(), e);
        } catch (Exception e) {
            log.error("Unexpected error during POST request to {}: {}", url, e.getMessage(), e);
            throw new RuntimeException("Failed to execute POST request: " + e.getMessage(), e);
        }
    }

    public JsonNode executePut(String endpoint, Object requestBody) throws Exception {
        String url = jiraConfig.getBaseUrl() + "/rest/api/3/" + endpoint;

        try (CloseableHttpClient client = createHttpClient()) {
            HttpPut request = new HttpPut(url);
            request.setHeader("Authorization", getAuthHeader());
            request.setHeader("Content-Type", "application/json");
            request.setHeader("Accept", "application/json");
            request.setHeader("User-Agent", "GroovyScriptRunner/1.0");

            if (requestBody != null) {
                String jsonBody = objectMapper.writeValueAsString(requestBody);
                request.setEntity(new StringEntity(jsonBody, ContentType.APPLICATION_JSON));
                log.debug("PUT body for {}: {}", url, jsonBody);
            }

            log.debug("Executing PUT request to: {}", url);

            return client.execute(request, response -> {
                String responseBody = new String(response.getEntity().getContent().readAllBytes());
                int statusCode = response.getCode();

                log.debug("Response status: {} for PUT {}", statusCode, url);

                if (statusCode >= 200 && statusCode < 300) {
                    return responseBody.isEmpty() ? objectMapper.createObjectNode() : objectMapper.readTree(responseBody);
                } else {
                    log.error("HTTP {} response for PUT {}: {}", statusCode, url, responseBody);
                    throw new RuntimeException("HTTP " + statusCode + ": " + responseBody);
                }
            });
        } catch (SocketTimeoutException e) {
            log.error("Socket timeout while connecting to Jira URL {}: {}", url, e.getMessage());
            throw new RuntimeException("Connection timeout - check proxy settings and network connectivity: " + e.getMessage(), e);
        } catch (ConnectException e) {
            log.error("Connection failed to Jira URL {}: {}", url, e.getMessage());
            throw new RuntimeException("Connection failed - verify Jira URL and proxy configuration: " + e.getMessage(), e);
        } catch (Exception e) {
            log.error("Unexpected error during PUT request to {}: {}", url, e.getMessage(), e);
            throw new RuntimeException("Failed to execute PUT request: " + e.getMessage(), e);
        }
    }

    public boolean executeDelete(String endpoint) throws Exception {
        String url = jiraConfig.getBaseUrl() + "/rest/api/3/" + endpoint;

        try (CloseableHttpClient client = createHttpClient()) {
            HttpDelete request = new HttpDelete(url);
            request.setHeader("Authorization", getAuthHeader());
            request.setHeader("Accept", "application/json");
            request.setHeader("User-Agent", "GroovyScriptRunner/1.0");

            log.debug("Executing DELETE request to: {}", url);

            return client.execute(request, response -> {
                int statusCode = response.getCode();
                String responseBody = "";

                if (response.getEntity() != null) {
                    responseBody = new String(response.getEntity().getContent().readAllBytes());
                }

                log.debug("Response status: {} for DELETE {}", statusCode, url);

                if (statusCode >= 200 && statusCode < 300) {
                    return true;
                } else {
                    log.error("HTTP {} response for DELETE {}: {}", statusCode, url, responseBody);
                    throw new RuntimeException("HTTP " + statusCode + ": " + responseBody);
                }
            });
        } catch (SocketTimeoutException e) {
            log.error("Socket timeout while connecting to Jira URL {}: {}", url, e.getMessage());
            throw new RuntimeException("Connection timeout - check proxy settings and network connectivity: " + e.getMessage(), e);
        } catch (ConnectException e) {
            log.error("Connection failed to Jira URL {}: {}", url, e.getMessage());
            throw new RuntimeException("Connection failed - verify Jira URL and proxy configuration: " + e.getMessage(), e);
        } catch (Exception e) {
            log.error("Unexpected error during DELETE request to {}: {}", url, e.getMessage(), e);
            throw new RuntimeException("Failed to execute DELETE request: " + e.getMessage(), e);
        }
    }

    public JsonNode executePatch(String endpoint, Object requestBody) throws Exception {
        String url = jiraConfig.getBaseUrl() + "/rest/api/3/" + endpoint;

        try (CloseableHttpClient client = createHttpClient()) {
            HttpPatch request = new HttpPatch(url);
            request.setHeader("Authorization", getAuthHeader());
            request.setHeader("Content-Type", "application/json");
            request.setHeader("Accept", "application/json");
            request.setHeader("User-Agent", "GroovyScriptRunner/1.0");

            if (requestBody != null) {
                String jsonBody = objectMapper.writeValueAsString(requestBody);
                request.setEntity(new StringEntity(jsonBody, ContentType.APPLICATION_JSON));
                log.debug("PATCH body for {}: {}", url, jsonBody);
            }

            log.debug("Executing PATCH request to: {}", url);

            return client.execute(request, response -> {
                String responseBody = new String(response.getEntity().getContent().readAllBytes());
                int statusCode = response.getCode();

                log.debug("Response status: {} for PATCH {}", statusCode, url);

                if (statusCode >= 200 && statusCode < 300) {
                    return responseBody.isEmpty() ? objectMapper.createObjectNode() : objectMapper.readTree(responseBody);
                } else {
                    log.error("HTTP {} response for PATCH {}: {}", statusCode, url, responseBody);
                    throw new RuntimeException("HTTP " + statusCode + ": " + responseBody);
                }
            });
        } catch (SocketTimeoutException e) {
            log.error("Socket timeout while connecting to Jira URL {}: {}", url, e.getMessage());
            throw new RuntimeException("Connection timeout - check proxy settings and network connectivity: " + e.getMessage(), e);
        } catch (ConnectException e) {
            log.error("Connection failed to Jira URL {}: {}", url, e.getMessage());
            throw new RuntimeException("Connection failed - verify Jira URL and proxy configuration: " + e.getMessage(), e);
        } catch (Exception e) {
            log.error("Unexpected error during PATCH request to {}: {}", url, e.getMessage(), e);
            throw new RuntimeException("Failed to execute PATCH request: " + e.getMessage(), e);
        }
    }

    /**
     * Test connection to Jira with current configuration
     */
    public boolean testConnection() {
        try {
            log.info("Testing connection to Jira: {}", jiraConfig.getBaseUrl());
            JsonNode response = executeGet("myself");
            log.info("Connection test successful. Connected as: {}",
                    response.has("displayName") ? response.get("displayName").asText() : "Unknown User");
            return true;
        } catch (Exception e) {
            log.error("Connection test failed: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Get connection status and configuration info (without sensitive data)
     */
    public JsonNode getConnectionInfo() {
        try {
            ObjectMapper mapper = new ObjectMapper();
            var info = mapper.createObjectNode();

            info.put("baseUrl", jiraConfig.getBaseUrl());
            info.put("username", jiraConfig.getUsername());
            info.put("proxyEnabled", proxyEnabled);

            if (proxyEnabled) {
                info.put("proxyHost", proxyHost);
                info.put("proxyPort", proxyPort);
                info.put("proxyAuthEnabled", proxyUsername != null && !proxyUsername.isEmpty());
            }

            info.put("connectionTimeout", connectionTimeout);
            info.put("socketTimeout", socketTimeout);
            info.put("requestTimeout", requestTimeout);

            // Test connection
            boolean connectionOk = testConnection();
            info.put("connectionStatus", connectionOk ? "OK" : "FAILED");

            return info;
        } catch (Exception e) {
            log.error("Failed to get connection info: {}", e.getMessage());
            ObjectMapper mapper = new ObjectMapper();
            var info = mapper.createObjectNode();
            info.put("error", e.getMessage());
            return info;
        }
    }
}