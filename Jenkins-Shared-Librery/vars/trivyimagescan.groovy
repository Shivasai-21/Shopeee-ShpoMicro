def call(Map config = [:]) {
    def imageName = config.imageName
    def imageTag = config.imageTag ?: env.BUILD_NUMBER
    def severity = config.severity ?: 'CRITICAL'
    def ignoreUnfixed = config.ignoreUnfixed == null
        ? true
        : config.ignoreUnfixed

    if (!imageName) {
        error "imageName is required for trivyImageScan"
    }

    def unfixedOption = ignoreUnfixed ? '--ignore-unfixed' : ''

    sh """
        trivy image \
          --exit-code 1 \
          --severity ${severity} \
          ${unfixedOption} \
          ${imageName}:${imageTag}
    """
}