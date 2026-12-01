
def call(Map config = [:]) {

    def timeoutMinutes = config.timeoutMinutes ?: 5

    timeout(time: timeoutMinutes, unit: 'MINUTES') {

        def qualityGate = waitForQualityGate(
            abortPipeline: true
        )

        echo "SonarQube Quality Gate Status: ${qualityGate.status}"

        if (qualityGate.status != 'OK') {
            error "SonarQube Quality Gate failed!"
        }
    }
}
