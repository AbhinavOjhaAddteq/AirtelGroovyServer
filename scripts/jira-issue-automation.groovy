// Automated issue management based on rules
def rules = params?.rules ?: [
        [
                name: "Auto-close old resolved issues",
                jql: "status = Resolved AND resolved < -30d",
                action: "transition",
                targetStatus: "Closed"
        ],
        [
                name: "Flag overdue high priority issues",
                jql: "priority in (Highest, High) AND duedate < now() AND resolution = Unresolved",
                action: "addLabel",
                label: "OVERDUE"
        ]
]

def results = []

try {
    rules.each { rule ->
        log.info("Processing rule: ${rule.name}")

        def issues = jira.searchIssues(rule.jql, 100)
        def processedCount = 0

        issues.issues.each { issue ->
            try {
                switch (rule.action) {
                    case "transition":
                        def transitions = jira.getIssueTransitions(issue.key)
                        def targetTransition = transitions.transitions.find {
                            it.to.name.toLowerCase() == rule.targetStatus.toLowerCase()
                        }

                        if (targetTransition) {
                            jira.transitionIssue(issue.key, targetTransition.id)
                            processedCount++
                        }
                        break

                    case "addLabel":
                        def updateData = [
                                update: [
                                        labels: [[add: rule.label]]
                                ]
                        ]
                        jira.updateIssue(issue.key, updateData)
                        processedCount++
                        break

                    case "addComment":
                        jira.addComment(issue.key, rule.comment ?: "Automated comment added by script")
                        processedCount++
                        break

                    case "assignToReporter":
                        if (issue.fields.reporter) {
                            def updateData = [
                                    update: [
                                            assignee: [[set: [accountId: issue.fields.reporter.accountId]]]
                                    ]
                            ]
                            jira.updateIssue(issue.key, updateData)
                            processedCount++
                        }
                        break
                }
            } catch (Exception e) {
                log.error("Failed to process issue ${issue.key} for rule ${rule.name}", e)
            }
        }

        results.add([
                ruleName: rule.name,
                issuesFound: issues.total,
                issuesProcessed: processedCount,
                success: true
        ])
    }

    return [
            success: true,
            rulesProcessed: rules.size(),
            results: results,
            timestamp: new Date()
    ]

} catch (Exception e) {
    log.error("Error in issue automation", e)
    return [
            success: false,
            error: e.message,
            partialResults: results
    ]
}