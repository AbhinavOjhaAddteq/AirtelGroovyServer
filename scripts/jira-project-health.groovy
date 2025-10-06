// Analyze project health metrics
def projectKey = params?.projectKey ?: "TEST"

try {
    log.info("Analyzing project health for: ${projectKey}")

    // Get project info
    def project = jira.getProject(projectKey)

    // Get various issue counts
    def totalIssues = jira.searchIssues("project = ${projectKey}")
    def openIssues = jira.searchIssues("project = ${projectKey} AND resolution = Unresolved")
    def inProgressIssues = jira.searchIssues("project = ${projectKey} AND status in ('In Progress', 'In Development')")
    def overdueIssues = jira.searchIssues("project = ${projectKey} AND duedate < now() AND resolution = Unresolved")

    // Issues by priority
    def highPriorityIssues = jira.searchIssues("project = ${projectKey} AND priority in (Highest, High) AND resolution = Unresolved")

    // Issues by assignee
    def unassignedIssues = jira.searchIssues("project = ${projectKey} AND assignee is EMPTY AND resolution = Unresolved")

    def healthScore = calculateHealthScore(
            totalIssues.issues.size(),
            openIssues.issues.size(),
            overdueIssues.issues.size(),
            unassignedIssues.issues.size()
    )

    return [
            success: true,
            projectKey: projectKey,
            projectName: project.name,
            healthScore: healthScore,
            metrics: [
                    totalIssues: totalIssues.issues != null ? totalIssues.issues.size() : 0,
                    openIssues: openIssues.issues != null ? openIssues.issues.size() : 0,
                    inProgressIssues: inProgressIssues.issues != null ? inProgressIssues.issues.size() : 0,
                    overdueIssues: overdueIssues.issues != null ? overdueIssues.issues.size() : 0,
                    highPriorityIssues: highPriorityIssues.issues != null ? highPriorityIssues.issues.size() : 0,
                    unassignedIssues: unassignedIssues.issues != null ? unassignedIssues.issues.size() : 0,
                    completionRate: (totalIssues.issues != null && openIssues.issues != null) ? Math.round(((totalIssues.issues.size() - openIssues.issues.size()) / Math.max(totalIssues.issues.size(), 1) * 100) * 100) / 100 : 0
            ],
            recommendations: generateRecommendations(
                    overdueIssues.issues.size(),
                    unassignedIssues.issues.size(),
                    highPriorityIssues.issues.size(),
                    healthScore
            )
    ]
} catch (Exception e) {
    log.error("Error analyzing project health", e)
    return [
            success: false,
            error: e.message
    ]
}

static def calculateHealthScore(totalIssues, openIssues, overdueIssues, unassignedIssues) {
    if (totalIssues <= 0) return 100

    totalIssues = totalIssues != null ? totalIssues : 0
    openIssues = openIssues != null ? openIssues : 0
    overdueIssues = overdueIssues != null ? overdueIssues : 0
    unassignedIssues = unassignedIssues != null ? unassignedIssues : 0

    def completionRate = (totalIssues - openIssues) / totalIssues
    def overdueRate = overdueIssues / Math.max(openIssues, 1)
    def unassignedRate = unassignedIssues / Math.max(openIssues, 1)

    def score = (completionRate * 50) +
            ((1 - overdueRate) * 30) +
            ((1 - unassignedRate) * 20)

    return Math.round(Math.max(0, Math.min(100, score as float * 100) as float) * 100) / 100
}

static def generateRecommendations(overdueCount, unassignedCount, highPriorityCount, healthScore) {
    def recommendations = []

    if (healthScore < 70) {
        recommendations.add("Project health is below optimal. Consider reviewing project management practices.")
    }

    if (overdueCount > 0) {
        recommendations.add(overdueCount + " overdue issues found. Review and update due dates or prioritize completion.")
    }

    if (unassignedCount > 5) {
        recommendations.add(unassignedCount + " unassigned issues found. Assign issues to team members for better tracking.")
    }

    if (highPriorityCount > 10) {
        recommendations.add(highPriorityCount + " high-priority issues are open. Focus on resolving critical issues first.")
    }

    if (recommendations.empty) {
        recommendations.add("Project health looks good! Keep up the excellent work.")
    }

    return recommendations
}