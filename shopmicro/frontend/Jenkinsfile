
@Library('shopmicro-library@main') _

pipeline {
    agent any

    triggers {
        githubPush()
    }
    tools {
            jdk 'jdk17'
            maven 'maven-3.10.2'
        }

    options {
        timestamps()
        disableConcurrentBuilds()
    }
    parameters {
        booleanParam(
            name: 'PUSH_TO_ECR',
            defaultValue: true,
            description: 'Push this build image to Amazon ECR'
        )
    }

    environment {
        AWS_REGION = 'ap-south-1'
        SERVICE_NAME = 'frontend'
        IMAGE_NAME = 'shopmicro-frontend'
        SERVICE_PATH = 'shopmicro/frontend'

        SONAR_PROJECT_KEY = 'shopmicro-frontend'
        SONAR_PROJECT_NAME = 'ShopMicro Frontend'
        IMAGE_TAG = ''
    }

    stages {

        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        stage('SonarQube Scan') {
            steps {
                script {
                    def scannerHome = tool 'SonarScanner'

                    withSonarQubeEnv('SonarQube') {
                        dir(env.SERVICE_PATH) {
                            withEnv(["PATH+SONAR=${scannerHome}/bin"]) {
                                sh '''
                                    sonar-scanner \
                                    -Dsonar.projectKey=shopmicro-frontend \
                                    -Dsonar.projectName="ShopMicro Frontend" \
                                    -Dsonar.sources=. \
                                    -Dsonar.exclusions="**/node_modules/**,**/dist/**"
                                '''
                            }
                        }
                    }
                }
            }
        }

        stage('Quality Gate') {
            steps {
                sonarqubequalitygate(
                    timeoutMinutes: 5
                )
            }
        }

        stage('Generate Image Tag') {
            steps {
                script {
                    def commitId = sh(
                        script: 'git rev-parse --short=12 HEAD',
                        returnStdout: true
                    ).trim()

                    def buildDate = sh(
                        script: 'date -u +%Y%m%d',
                        returnStdout: true
                    ).trim()

                    env.IMAGE_TAG = "${commitId}-${buildDate}"

                    echo "Git Commit: ${commitId}"
                    echo "Image Tag: ${env.IMAGE_TAG}"
                }
            }
        }

        stage('Docker Build') {
            steps {
                dockerbuild(
                    imageName: env.IMAGE_NAME,
                    imageTag: env.IMAGE_TAG,
                    dockerfilePath: env.SERVICE_PATH
                )
            }
        }

        stage('Trivy Scan') {
            steps {
                trivyimagescan(
                    imageName: env.IMAGE_NAME,
                    imageTag: env.IMAGE_TAG,
                    severity: 'CRITICAL'
                )
            }
        }

        stage('ECR Push') {
            when {
                expression {
                    return params.PUSH_TO_ECR
                }
            }
            steps {
                script {
                    def registry = ecrlogin(region: env.AWS_REGION)

                    ecrpush(
                        registry: registry,
                        repository: env.IMAGE_NAME,
                        imageName: env.IMAGE_NAME,
                        imageTag: env.IMAGE_TAG
                    )
                }
            }
        }
    }

    post {
        success {
            echo "Pipeline completed successfully."
            echo "Service: ${env.SERVICE_NAME}"
            echo "Image: ${env.IMAGE_NAME}:${env.IMAGE_TAG}"
        }

        failure {
            echo "Pipeline failed. Please check the failed stage."
        }

        unstable {
            echo "Pipeline completed with unstable status. Check test results."
        }

        always {
            echo "Build Number: ${env.BUILD_NUMBER}"

            archiveArtifacts(
                artifacts: '**/trivy-*.json,**/trivy-*.html,**/target/surefire-reports/*.xml',
                allowEmptyArchive: true,
                fingerprint: true
            )
            script {
                if (env.IMAGE_TAG) {
                    sh """
                        docker rmi -f ${env.IMAGE_NAME}:${env.IMAGE_TAG} || true
                    """
                }
            }
        }

        cleanup {
            echo "Post-build processing completed."
        }
    }
}
