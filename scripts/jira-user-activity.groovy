def userAccountId = params?.userAccountId
def daysBack = params?.daysBack ?: 7

if (!userAccountId) {
    // Get current user if not specified
    try {
        def currentUser = jira.getCurrentUser()
        userAccountId = currentUser.accountId.asText()
    } catch (Exception e) {
        return [
                success: false,
                error: "No user specified and cannot get current user: ${e.message}"
        ]
    }
}

try {
    log.info("Analyzing activity for user: ${userAccountId}")

    // Get user info
    def user = jira.getUser(userAccountId)

    // Search for issues assigned to user
    def assignedIssues = jira.searchIssues("assignee = ${userAccountId} AND updated >= -${daysBack}d", 50, null, "id,key,summary")

    // Search for issues where user logged work
    def workloggedIssues = jira.searchIssues("worklogAuthor = ${userAccountId} AND worklogDate >= -${daysBack}d", 50, null, "id,key,summary")

    // log.info("Analyzing workloggedIssues for user: ${workloggedIssues}")

    def activitySummary = [
            issuesWorkedOn: [],
            totalTimeLogged: 0,
            issuesAssigned: assignedIssues.issues.size(),
            issuesWithWorklogs: 0
    ]

    // Analyze worklog data
    def processedIssues = [] as Set

    workloggedIssues.issues.each { issue ->
        if (!processedIssues.contains(issue.key)) {
            processedIssues.add(issue.key)

            def worklogs = jira.getWorklogs(issue.key.asText())
            def userWorklogs = worklogs.worklogs.findAll {
                it.author.accountId.asText() == userAccountId
            }

            if (userWorklogs) {
                def issueTimeSpent = userWorklogs.sum { it.timeSpentSeconds.asInt() ?: 0 }
                activitySummary.totalTimeLogged += issueTimeSpent
                activitySummary.issuesWithWorklogs++

                activitySummary.issuesWorkedOn.add([
                        key: issue.key,
                        summary: issue.fields.summary,
                        timeSpentHours: Math.round(issueTimeSpent / 3600 * 100) / 100,
                        worklogCount: userWorklogs.size(),
                        lastWorked: userWorklogs.max { it.created }.created
                ])
            }
        }
    }

    return [
            success: true,
            user: [
                    displayName: user.displayName,
                    emailAddress: user.emailAddress,
                    accountId: user.accountId
            ],
            period: daysBack + " days",
            summary: [
                    totalTimeLoggedHours: Math.round(activitySummary.totalTimeLogged / 3600 * 100) / 100,
                    issuesAssigned: activitySummary.issuesAssigned,
                    issuesWithWorklogs: activitySummary.issuesWithWorklogs,
                    averageHoursPerDay: Math.round((activitySummary.totalTimeLogged / 3600 / daysBack) * 100) / 100
            ],
            issuesWorkedOn: activitySummary.issuesWorkedOn.sort { -it.timeSpentHours }
    ]

} catch (Exception e) {
    log.error("Error analyzing user activity", e)
    return [
            success: false,
            error: e.message
    ]
}