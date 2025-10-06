// Create a new Jira issue
def projectKey = params?.projectKey ?: "TEST"
def summary = params?.summary ?: "Test Issue Created via Groovy"
def description = params?.description ?: "This issue was created using a Groovy script"
def issueType = params?.issueType ?: "Task"

try {
    def issueData = [
            fields: [
                    project: [key: projectKey],
                    summary: summary,
                    description: [
                            type: "doc",
                            version: 1,
                            content: [
                                    [
                                            type: "paragraph",
                                            content: [
                                                    [type: "text", text: description]
                                            ]
                                    ]
                            ]
                    ],
                    issuetype: [name: issueType]
            ]
    ]

    log.info("Creating issue in project: ${projectKey}")
    def result = jira.createIssue(issueData)

    return [
            success: true,
            issueKey: result.key,
            issueId: result.id,
            message: "Issue created successfully"
    ]
} catch (Exception e) {
    log.error("Error creating issue", e)
    return [
            success: false,
            error: e.message
    ]
}