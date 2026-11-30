def call(Map config = [:]) {
    def servicePath = config.servicePath
    def goals = config.goals ?: 'clean verify'

    if (!servicePath) {
        error "servicePath is required for mavenBuild"
    }

    dir(servicePath) {
        sh "mvn -B ${goals}"
    }
}