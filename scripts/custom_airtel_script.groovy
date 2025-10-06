//import com.atlassian.jira.component.ComponentAccessor
//import com.atlassian.jira.issue.CustomFieldManager

import jakarta.xml.bind.DatatypeConverter

def issue = params?.issue

//def customFieldManager = ComponentAccessor.getCustomFieldManager()

//def jiraNumber = customFieldManager.getCustomFieldObject("customfield_15828")

def environment = "customfield_18691"

String jiraNumber_value = issue?.getKey();
String environment_value = issue?.fields[environment];

def initialSize = 4096000
def sout = new ByteArrayOutputStream(initialSize)

def serr = new ByteArrayOutputStream(initialSize)



//String baseURL = "http://10.248.8.3:8080/job/AGILE/job/AirtelWork/job/config_changes/job/config_changes/buildWithPara…+jiraNumber_value+"&ENVIRONMENT="+environment_value+"";
String baseURL = "/api/scripts/test"
String snowUser = "admin";
String snowPass = "password";
URL url = new URL(baseURL);
HttpURLConnection connection = url.openConnection() as HttpURLConnection;
String userpass = snowUser + ":" + snowPass;
String basicAuth = "Basic " + DatatypeConverter.printBase64Binary(userpass.getBytes());
connection.setRequestProperty("Authorization", basicAuth)
connection.requestMethod = "POST"
connection.doOutput = true
connection.setRequestProperty("Content-Type", "application/json;charset=UTF-8")

connection.connect();
log.warn ("Status="+connection.getResponseCode() as String)
log.warn(baseURL)
