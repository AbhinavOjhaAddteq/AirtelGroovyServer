// Search for issues using JQL
def jqlQuery = params?.jql ?: "project = TEST AND status != Done"
def maxResults = params?.maxResults ?: 10

try {
    log.info("Searching issues with JQL: ${jqlQuery}")
    def searchResult = jira.searchIssues(jqlQuery, maxResults, null, "key,summary,status,assignee,priority")

    def issues = searchResult.issues.collect { issue ->
        [
                key: issue.key,
                summary: issue.fields?.summary,
                status: issue.fields?.status?.name,
                assignee: issue.fields?.assignee?.displayName?.asText() ?: "Unassigned",
                priority: issue.fields?.priority?.name?.asText() ?: "None"
        ]
    }

    return [
            success: true,
            // total: searchResult.total,
            issueCount: issues.size(),
            issues: issues
    ]
} catch (Exception e) {
    log.error("Error searching issues", e)
    return [
            success: false,
            error: e.message
    ]
}