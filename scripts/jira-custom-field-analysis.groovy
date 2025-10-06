// Analyze custom field usage across issues
def projectKey = params?.projectKey ?: "TEST"
def customFieldName = params?.customFieldName

try {
    log.info("Analyzing custom fields for project: ${projectKey}")

    // Get all fields to find custom field IDs
    def allFields = jira.getFields()

    def customFields = allFields.findAll { it.custom }

    def analysis = [
            projectKey: projectKey,
            totalCustomFields: customFields.size(),
            fieldAnalysis: []
    ]

    // If specific field requested, analyze only that one
    def fieldsToAnalyze = customFieldName ?
            customFields.findAll { it.name.asText().toLowerCase().contains(customFieldName.toLowerCase()) } :
            customFields.take(10) // Analyze top 10 to avoid overwhelming results

    fieldsToAnalyze.each { field ->
        log.info("Analyzing field: ${field.name}")

        try {
            // Search for issues with this field populated
            def issuesWithField = jira.searchIssues("project = ${projectKey} AND ${field.name} is not EMPTY")
            def totalIssues = jira.searchIssues("project = ${projectKey}")

            def issueCount = totalIssues.issues != null ? totalIssues.issues.size() : 0
            def issueCountWithField = issuesWithField.issues != null ? issuesWithField.issues.size() : 0

            def usagePercentage = issueCount > 0 ?
                    Math.round((issueCountWithField / issueCount * 100) * 100) / 100 : 0

            analysis.fieldAnalysis.add([
                    fieldId: field.id,
                    fieldName: field.name,
                    fieldType: field.schema?.type?.asText() ?: "unknown",
                    issuesWithValue: issueCountWithField,
                    totalIssues: issueCount,
                    usagePercentage: usagePercentage,
                    recommendation: usagePercentage < 10 ? "Consider if this field is necessary" :
                            usagePercentage < 50 ? "Field usage could be improved" :
                                    "Good field adoption"
            ])
        } catch (Exception e) {
            log.warn("Could not analyze field ${field.name}: ${e.message}")
            analysis.fieldAnalysis.add([
                    fieldId: field.id,
                    fieldName: field.name,
                    error: "Analysis failed: ${e.message}"
            ])
        }
    }

    return [
            success: true,
            analysis: analysis
    ]

} catch (Exception e) {
    log.error("Error analyzing custom fields", e)
    return [
            success: false,
            error: e.message
    ]
}