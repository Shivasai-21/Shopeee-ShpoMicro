
def call(Map config = [:]) {

    def servicePath = config.servicePath
    def projectKey = config.projectKey
    def projectName = config.projectName

    if (!servicePath || !projectKey) {
        error "servicePath and projectKey are required"
    }

    def sonarInstallation = config.sonarInstallation ?: 'SonarQube'

    withSonarQubeEnv(sonarInstallation) {

        dir(servicePath) {

            sh """
                mvn sonar:sonar \
                    -Dsonar.projectKey=${projectKey} \
                    -Dsonar.projectName="${projectName ?: projectKey}"
            """
        }
    }
}
