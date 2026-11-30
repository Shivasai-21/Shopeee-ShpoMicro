def call(Map config = [:]) {
    def registry = config.registry
    def repository = config.repository
    def imageName = config.imageName
    def imageTag = config.imageTag ?: env.BUILD_NUMBER

    if (!registry || !repository || !imageName) {
        error "registry, repository and imageName are required for ecrPush"
    }

    def remoteImage = "${registry}/${repository}:${imageTag}"

    sh """
        docker tag ${imageName}:${imageTag} ${remoteImage}
        docker push ${remoteImage}
    """

    return remoteImage
}