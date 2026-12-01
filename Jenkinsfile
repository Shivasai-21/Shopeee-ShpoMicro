
@Library('shopmicro-library@main') _

pipeline {
    agent any

    tools {
        maven 'maven-3.10.2'
    }

    triggers {
        githubPush()
    }

    options {
        timestamps()
        disableConcurrentBuilds()
    }

    parameters {
        choice(
            name: 'SERVICE',
            choices: ['auto', 'product-service', 'order-service', 'frontend'],
            description: 'Select auto for GitHub change detection, or choose one service for a manual build'
        )
    }

    environment {
        AWS_REGION = 'ap-south-1'
    }

    stages {

        stage('Checkout') {
            steps {
                checkout scm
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

        stage('Detect Changed Services') {
            steps {
                script {
                    def changedServices = [] as Set

                    if (params.SERVICE != 'auto') {
                        changedServices.add(params.SERVICE)
                    } else {
                        currentBuild.changeSets.each { changeSet ->
                            changeSet.items.each { entry ->
                                entry.affectedFiles.each { file ->
                                    def path = file.path

                                    if (path.startsWith('shopmicro/product-service/')) {
                                        changedServices.add('product-service')
                                    }

                                    if (path.startsWith('shopmicro/order-service/')) {
                                        changedServices.add('order-service')
                                    }

                                    if (path.startsWith('shopmicro/frontend/')) {
                                        changedServices.add('frontend')
                                    }
                                }
                            }
                        }
                    }

                    env.CHANGED_SERVICES = changedServices.join(',')

                    if (changedServices.isEmpty()) {
                        echo 'No service changes detected. Skipping image build.'
                    } else {
                        echo "Services to build: ${env.CHANGED_SERVICES}"
                    }
                }
            }
        }

        stage('Build, Scan and Push') {
            when {
                expression {
                    return env.CHANGED_SERVICES?.trim()
                }
            }

            steps {
                script {
                    def services = env.CHANGED_SERVICES.split(',')

                    // Authenticate once before pushing images
                    def registry = ecrlogin(
                        region: env.AWS_REGION
                    )

                    services.each { service ->

                        echo "Processing service: ${service}"

                        def servicePath = "shopmicro/${service}"
                        def imageName = "shopmicro-${service}"

                        // Maven build for Java microservices only
                        if (service == 'product-service' ||
                            service == 'order-service') {

                            stage("Maven Build - ${service}") {
                                mavenbuild(
                                    servicePath: servicePath,
                                    goals: 'clean verify'
                                )
                            }
                        }

                        // Build only the selected service image
                        stage("Docker Build - ${service}") {
                            dockerbuild(
                                imageName: imageName,
                                imageTag: env.IMAGE_TAG,
                                dockerfilePath: servicePath
                            )
                        }

                        // Scan only the selected service image
                        stage("Trivy Scan - ${service}") {
                            trivyimagescan(
                                imageName: imageName,
                                imageTag: env.IMAGE_TAG,
                                severity: 'CRITICAL'
                            )
                        }

                        // Push only the selected service image
                        stage("ECR Push - ${service}") {
                            ecrpush(
                                registry: registry,
                                repository: imageName,
                                imageName: imageName,
                                imageTag: env.IMAGE_TAG
                            )
                        }
                    }
                }
            }
        }
    }

    post {
        success {
            echo 'Pipeline completed successfully.'
        }

        failure {
            echo 'Pipeline failed. Check the stage logs.'
        }

        always {
            echo "Build number: ${BUILD_NUMBER}"
        }
    }
}
