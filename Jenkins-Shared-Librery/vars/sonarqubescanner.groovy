
def call(Map config = [:]) {

    def servicePath = config.servicePath
    def projectKey = config.projectKey
    def projectName = config.projectName ?: projectKey
    def sonarInstallation = config.sonarInstallation ?: 'SonarQube'

    if (!servicePath || !projectKey) {
        error "servicePath and projectKey are required"
    }

    withSonarQubeEnv(sonarInstallation) {

        dir(servicePath) {

            sh """
                mvn org.sonarsource.scanner.maven:sonar-maven-plugin:sonar \
                    -Dsonar.projectKey=${projectKey} \
                    -Dsonar.projectName="${projectName}"
            """
        }
    }
}
