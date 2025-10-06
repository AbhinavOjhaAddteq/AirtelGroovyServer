// Bulk update multiple issues
def issueKeys = params?.issueKeys ?: []
def newAssignee = params?.assignee
def newStatus = params?.status

if (!issueKeys) {
    return [
            success: false,
            error: "No issue keys provided"
    ]
}

try {
    def results = []

    issueKeys.each { issueKey ->
        try {
            def updateData = [:]

            if (newAssignee) {
                updateData.assignee = [[set: [accountId: newAssignee]]]
            }

            if (updateData) {
                jira.updateIssue(issueKey, [update: updateData])
                results.add([issueKey: issueKey, status: "updated"])
            }

            // Handle status transitions separately
            if (newStatus) {
                def transitions = jira.getIssueTransitions(issueKey)

                def targetTransition = transitions.transitions.find {
                    it.to.name.asText().toLowerCase() == newStatus.toLowerCase()
                }

                if (targetTransition != null) {
                    jira.transitionIssue(issueKey, targetTransition.id.asText())
                    def resultMessage = "transitioned to " + newStatus
                    results.add([issueKey: issueKey, status: resultMessage])
                }
            }

        } catch (Exception e) {
            log.error("Failed to update issue: ${issueKey}", e)
            results.add([issueKey: issueKey, status: "failed", error: e.message])
        }
    }

    return [
            success: true,
            results: results,
            message: "Bulk update completed"
    ]
} catch (Exception e) {
    log.error("Error in bulk update", e)
    return [
            success: false,
            error: e.message
    ]
}