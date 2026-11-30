def call(Map config = [:]) {
    def imageName = config.imageName
    def imageTag = config.imageTag ?: env.BUILD_NUMBER
    def dockerfilePath = config.dockerfilePath ?: '.'

    if (!imageName) {
        error "imageName is required for dockerBuild"
    }

    sh """
        docker build \
          -t ${imageName}:${imageTag} \
          ${dockerfilePath}
    """
}