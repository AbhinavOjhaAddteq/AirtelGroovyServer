package com.airtel.groovyrunner.service;

import com.fasterxml.jackson.databind.JsonNode;
import groovy.lang.Binding;
import groovy.lang.GroovyShell;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class GroovyScriptService {

    @Value("${groovy.script.directory:./scripts}")
    private String scriptDirectory;

    private final JiraApiService jiraApiService;

    public Object executeScript(String fileName, Object parameters) throws Exception {
        log.info("Executing Groovy script: {} with parameters: {}", fileName, parameters);

        // Validate file name to prevent path traversal
        if (fileName.contains("..") || fileName.contains("/") || fileName.contains("\\")) {
            throw new IllegalArgumentException("Invalid file name: " + fileName);
        }

        Path scriptPath = Paths.get(scriptDirectory, fileName);

        if (!Files.exists(scriptPath)) {
            throw new IllegalArgumentException("Script file not found: " + fileName);
        }

        // Read the script content
        String scriptContent = Files.readString(scriptPath);

        // Create binding with parameters
        Binding binding = new Binding();
        binding.setVariable("params", parameters);
        binding.setVariable("log", log);

        // Add Jira service wrapper to binding
        binding.setVariable("jira", createJiraWrapper());

        // Execute the script
        GroovyShell shell = new GroovyShell(binding);
        Object result = shell.evaluate(scriptContent);

        log.info("Script execution completed successfully");
        return result;
    }

    private Object createJiraWrapper() {
        return new Object() {
            // Issue operations
            public Object getIssue(String issueKey) {
                try {
                    return jiraApiService.executeGet("issue/" + issueKey);
                } catch (Exception e) {
                    log.error("Failed to get issue: {}", issueKey, e);
                    throw new RuntimeException("Failed to get issue: " + e.getMessage());
                }
            }

            public Object createIssue(Map<String, Object> issueData) {
                try {
                    return jiraApiService.executePost("issue", issueData);
                } catch (Exception e) {
                    log.error("Failed to create issue", e);
                    throw new RuntimeException("Failed to create issue: " + e.getMessage());
                }
            }

            public Object updateIssue(String issueKey, Map<String, Object> updateData) {
                try {
                    return jiraApiService.executePut("issue/" + issueKey, updateData);
                } catch (Exception e) {
                    log.error("Failed to update issue: {}", issueKey, e);
                    throw new RuntimeException("Failed to update issue: " + e.getMessage());
                }
            }

            public Object transitionIssue(String issueKey, String transitionId) {
                try {
                    Map<String, Object> transitionData = new HashMap<>();
                    Map<String, Object> transition = new HashMap<>();
                    transition.put("id", transitionId);
                    transitionData.put("transition", transition);
                    return jiraApiService.executePost("issue/" + issueKey + "/transitions", transitionData);
                } catch (Exception e) {
                    log.error("Failed to transition issue: {}", issueKey, e);
                    throw new RuntimeException("Failed to transition issue: " + e.getMessage());
                }
            }

            public Object getIssueTransitions(String issueKey) {
                try {
                    return jiraApiService.executeGet("issue/" + issueKey + "/transitions");
                } catch (Exception e) {
                    log.error("Failed to get transitions for issue: {}", issueKey, e);
                    throw new RuntimeException("Failed to get transitions: " + e.getMessage());
                }
            }

            // Search operations
            public Object searchIssues(String jql, Integer maxResults, String nextPageToken, String fields, String expand) {
                try {
                    if (maxResults == null) maxResults = 50;

                    StringBuilder endpoint = new StringBuilder("search/jql?jql=")
                            .append(java.net.URLEncoder.encode(jql, StandardCharsets.UTF_8))
                            .append("&maxResults=").append(maxResults);

                    if (nextPageToken != null) {
                        endpoint.append("&nextPageToken=").append(nextPageToken);
                    }

                    if (fields != null && !fields.trim().isEmpty()) {
                        endpoint.append("&fields=").append(java.net.URLEncoder.encode(fields, StandardCharsets.UTF_8));
                    }

                    if (expand != null && !expand.trim().isEmpty()) {
                        endpoint.append("&expand=").append(java.net.URLEncoder.encode(expand, StandardCharsets.UTF_8));
                    }

                    return jiraApiService.executeGet(endpoint.toString());
                } catch (Exception e) {
                    log.error("Failed to search issues with JQL: {}", jql, e);
                    throw new RuntimeException("Failed to search issues: " + e.getMessage());
                }
            }

            public Object searchIssues(String jql, Integer maxResults, String nextPageToken, String fields) {
                return searchIssues(jql, maxResults, nextPageToken, fields, null);
            }

            public Object searchIssues(String jql, Integer maxResults, String nextPageToken) {
                return searchIssues(jql, maxResults, nextPageToken, null, null);
            }

            public Object searchIssues(String jql, Integer maxResults) {
                return searchIssues(jql, maxResults, null, null, null);
            }

            public Object searchIssues(String jql) {
                return searchIssues(jql, 50, null, null, null);
            }

            // Enhanced search with pagination helper
            public Object searchAllIssues(String jql, Integer batchSize) {
                try {
                    if (batchSize == null) batchSize = 100;

                    List<Object> allIssues = new java.util.ArrayList<>();
                    int startAt = 0;
                    boolean hasMore = true;
                    String nextPageToken = null;

                    while (hasMore) {
                        Object searchResult = searchIssues(jql, batchSize, nextPageToken);

                        // Assuming searchResult is a JsonNode, extract issues and pagination info
                        JsonNode resultNode = (JsonNode) searchResult;

                        if (nextPageToken == null && resultNode.get("nextPageToken") != null) {
                            nextPageToken = resultNode.get("nextPageToken").toString();
                        }

                        com.fasterxml.jackson.databind.JsonNode issuesNode = resultNode.get("issues");
                        if (issuesNode != null && issuesNode.isArray()) {
                            for (com.fasterxml.jackson.databind.JsonNode issue : issuesNode) {
                                allIssues.add(issue);
                            }
                        }

                        startAt += batchSize;
                        hasMore = resultNode.get("isLast").asBoolean();

                        log.info("Retrieved {} issues", allIssues.size());
                    }

                    // Create result similar to regular search but with all issues
                    Map<String, Object> result = new HashMap<>();
                    result.put("total", allIssues.size());
                    result.put("maxResults", allIssues.size());
                    result.put("startAt", 0);
                    result.put("issues", allIssues);

                    return result;

                } catch (Exception e) {
                    log.error("Failed to search all issues with JQL: " + jql, e);
                    throw new RuntimeException("Failed to search all issues: " + e.getMessage());
                }
            }

            // Project operations
            public Object getProject(String projectKey) {
                try {
                    return jiraApiService.executeGet("project/" + projectKey);
                } catch (Exception e) {
                    log.error("Failed to get project: {}", projectKey, e);
                    throw new RuntimeException("Failed to get project: " + e.getMessage());
                }
            }

            public Object getAllProjects() {
                try {
                    return jiraApiService.executeGet("project");
                } catch (Exception e) {
                    log.error("Failed to get all projects", e);
                    throw new RuntimeException("Failed to get projects: " + e.getMessage());
                }
            }

            // User operations
            public Object getCurrentUser() {
                try {
                    return jiraApiService.executeGet("myself");
                } catch (Exception e) {
                    log.error("Failed to get current user", e);
                    throw new RuntimeException("Failed to get current user: " + e.getMessage());
                }
            }

            public Object getUser(String accountId) {
                try {
                    return jiraApiService.executeGet("user?accountId=" + accountId);
                } catch (Exception e) {
                    log.error("Failed to get user: {}", accountId, e);
                    throw new RuntimeException("Failed to get user: " + e.getMessage());
                }
            }

            // Comment operations
            public Object addComment(String issueKey, String commentText) {
                try {
                    Map<String, Object> commentData = new HashMap<>();
                    Map<String, Object> body = new HashMap<>();
                    body.put("type", "doc");
                    body.put("version", 1);

                    Map<String, Object> textContent = new HashMap<>();
                    textContent.put("type", "text");
                    textContent.put("text", commentText);

                    Map<String, Object> paragraph = new HashMap<>();
                    paragraph.put("type", "paragraph");
                    paragraph.put("content", List.of(textContent));

                    body.put("content", List.of(paragraph));
                    commentData.put("body", body);

                    return jiraApiService.executePost("issue/" + issueKey + "/comment", commentData);
                } catch (Exception e) {
                    log.error("Failed to add comment to issue: {}", issueKey, e);
                    throw new RuntimeException("Failed to add comment: " + e.getMessage());
                }
            }

            public Object getComments(String issueKey) {
                try {
                    return jiraApiService.executeGet("issue/" + issueKey + "/comment");
                } catch (Exception e) {
                    log.error("Failed to get comments for issue: {}", issueKey, e);
                    throw new RuntimeException("Failed to get comments: " + e.getMessage());
                }
            }

            // Worklog operations
            public Object addWorklog(String issueKey, String timeSpent, String comment) {
                try {
                    Map<String, Object> worklogData = new HashMap<>();
                    worklogData.put("timeSpent", timeSpent);

                    if (comment != null) {
                        Map<String, Object> commentBody = new HashMap<>();
                        commentBody.put("type", "doc");
                        commentBody.put("version", 1);

                        Map<String, Object> textContent = new HashMap<>();
                        textContent.put("type", "text");
                        textContent.put("text", comment);

                        Map<String, Object> paragraph = new HashMap<>();
                        paragraph.put("type", "paragraph");
                        paragraph.put("content", List.of(textContent));

                        commentBody.put("content", List.of(paragraph));
                        worklogData.put("comment", commentBody);
                    }

                    return jiraApiService.executePost("issue/" + issueKey + "/worklog", worklogData);
                } catch (Exception e) {
                    log.error("Failed to add worklog to issue: {}", issueKey, e);
                    throw new RuntimeException("Failed to add worklog: " + e.getMessage());
                }
            }

            public Object addWorklog(String issueKey, String timeSpent) {
                return addWorklog(issueKey, timeSpent, null);
            }

            public Object getWorklogs(String issueKey) {
                try {
                    return jiraApiService.executeGet("issue/" + issueKey + "/worklog");
                } catch (Exception e) {
                    log.error("Failed to get worklogs for issue: {}", issueKey, e);
                    throw new RuntimeException("Failed to get worklogs: " + e.getMessage());
                }
            }

            // Custom field operations
            public Object getFields() {
                try {
                    return jiraApiService.executeGet("field");
                } catch (Exception e) {
                    log.error("Failed to get fields", e);
                    throw new RuntimeException("Failed to get fields: " + e.getMessage());
                }

            }

            // Utility methods
            public String createJql(Map<String, String> conditions) {
                if (conditions == null || conditions.isEmpty()) {
                    return "";
                }

                return conditions.entrySet().stream()
                        .map(entry -> entry.getKey() + " = \"" + entry.getValue() + "\"")
                        .collect(java.util.stream.Collectors.joining(" AND "));
            }

            // Bulk operations
            public Object bulkUpdateIssues(List<String> issueKeys, Map<String, Object> updateData) {
                try {
                    List<Map<String, Object>> issueUpdates = issueKeys.stream()
                            .map(key -> {
                                Map<String, Object> issueUpdate = new HashMap<>();
                                issueUpdate.put("key", key);
                                issueUpdate.put("update", updateData);
                                return issueUpdate;
                            })
                            .collect(java.util.stream.Collectors.toList());

                    Map<String, Object> bulkData = new HashMap<>();
                    bulkData.put("issueUpdates", issueUpdates);
                    return jiraApiService.executePost("issue/bulk", bulkData);
                } catch (Exception e) {
                    log.error("Failed to bulk update issues", e);
                    throw new RuntimeException("Failed to bulk update issues: " + e.getMessage());
                }
            }
        };
    }
}