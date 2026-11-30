def call(Map config = [:]) {
    def region = config.region ?: 'ap-south-1'

    def accountId = sh(
        script: 'aws sts get-caller-identity --query Account --output text',
        returnStdout: true
    ).trim()

    def registry = "${accountId}.dkr.ecr.${region}.amazonaws.com"

    sh """
        aws ecr get-login-password --region ${region} |
        docker login --username AWS --password-stdin ${registry}
    """

    return registry
}