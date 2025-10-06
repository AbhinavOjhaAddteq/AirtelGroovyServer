// Generate worklog report for issues
def jqlQuery = params?.jql ?: "project = TEST AND worklogDate >= startOfWeek()"
def maxResults = params?.maxResults ?: 50

try {
    log.info("Generating worklog report for: ${jqlQuery}")
    def fields = "id,key,summary"
    def searchResult = jira.searchIssues(jqlQuery, maxResults, null, fields)

    def worklogSummary = []
    def totalTimeSpent = 0

    searchResult.issues.each { issue ->
        def worklogs = jira.getWorklogs(issue.key.asText())

        def issueTimeSpent = 0
        def worklogEntries = []

        worklogs.worklogs?.each { worklog ->
            // log.info("Generating worklog report for worklog : ${worklog}")
            issueTimeSpent += worklog.timeSpentSeconds.asInt() ?: 0
            worklogEntries.add([
                    author: worklog.author.displayName,
                    timeSpent: worklog.timeSpent,
                    comment: worklog.comment?.content?.collect { it.content?.collect { it.text }?.join(" ") }?.join(" ") ?: "",
                    created: worklog.created
            ])
        }

        totalTimeSpent += issueTimeSpent

        worklogSummary.add([
                issueKey: issue.key,
                summary: issue.fields?.summary,
                timeSpentSeconds: issueTimeSpent,
                timeSpentHours: Math.round(issueTimeSpent / 3600 * 100) / 100,
                worklogCount: worklogEntries.size(),
                worklogs: worklogEntries
        ])
    }

    return [
            success: true,
            totalIssues: worklogSummary.size(),
            totalTimeSpentHours: Math.round(totalTimeSpent / 3600 * 100) / 100,
            worklogSummary: worklogSummary
    ]
} catch (Exception e) {
    log.error("Error generating worklog report", e)
    return [
            success: false,
            error: e.message
    ]
}