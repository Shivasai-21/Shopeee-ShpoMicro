def call(Map config = [:]) {
    def imageName = config.imageName
    def imageTag = config.imageTag ?: env.BUILD_NUMBER
    def severity = config.severity ?: 'CRITICAL'
    def ignoreUnfixed = config.ignoreUnfixed == null ? true : config.ignoreUnfixed

    if (!imageName) {
        error "imageName is required"
    }

    def unfixedOption = ignoreUnfixed ? '--ignore-unfixed' : ''
    def reportFile = "trivy-${imageName}-${imageTag}.json"

    sh """
        mkdir -p /var/lib/jenkins/.cache/trivy

        docker run --rm \
          -v /var/run/docker.sock:/var/run/docker.sock \
          -v /var/lib/jenkins/.cache/trivy:/root/.cache/ \
          -v "\${WORKSPACE}:/work" \
          aquasec/trivy:0.57.1 \
          image \
          --format json \
          --output /work/${reportFile} \
          --exit-code 1 \
          --severity ${severity} \
          ${unfixedOption} \
          ${imageName}:${imageTag}
    """
}