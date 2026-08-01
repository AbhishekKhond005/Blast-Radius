// BlastRadius - Shared Jenkins Pipeline
// Triggered by GitHub webhook on push to main
// Builds all services, runs tests, builds Docker images, and deploys via Docker Compose

pipeline {
    agent any

    tools {
        jdk 'jdk21'
        maven 'maven3'
    }

    environment {
        DOCKER_REGISTRY = 'docker.io/blastradius'  // Change to your registry
        COMPOSE_FILE = 'docker-compose.yml'
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        stage('Build & Unit Test') {
            steps {
                // Multi-module Maven build — all services in one shot
                sh 'mvn clean package -DskipTests=false'
            }
        }

        stage('Static Analysis') {
            steps {
                script {
                    try {
                        sh 'mvn checkstyle:check spotbugs:check'
                    } catch (Exception e) {
                        echo 'Static analysis found issues (non-blocking): ' + e.getMessage()
                    }
                }
            }
        }

        stage('Build Docker Images') {
            steps {
                script {
                    def services = [
                        'api-gateway', 'auth-service', 'service-registry',
                        'telemetry-ingestion', 'anomaly-detection', 'incident-orchestration',
                        'escalation-notification', 'war-room', 'runbook-automation',
                        'postmortem', 'chaos-demo-generator', 'sla-error-budget'
                    ]
                    services.each { service ->
                        sh """
                            docker build -t ${DOCKER_REGISTRY}/${service}:latest \
                                -f services/${service}/Dockerfile .
                        """
                    }
                }
            }
        }

        stage('Push to Registry') {
            when {
                branch 'main'
            }
            steps {
                script {
                    docker.withRegistry('', 'docker-hub-credentials') {
                        def services = [
                            'api-gateway', 'auth-service', 'service-registry',
                            'telemetry-ingestion', 'anomaly-detection', 'incident-orchestration',
                            'escalation-notification', 'war-room', 'runbook-automation',
                            'postmortem', 'chaos-demo-generator', 'sla-error-budget'
                        ]
                        services.each { service ->
                            docker.image("${DOCKER_REGISTRY}/${service}:latest").push()
                            docker.image("${DOCKER_REGISTRY}/${service}:latest").push("${env.BUILD_NUMBER}")
                        }
                    }
                }
            }
        }

        stage('Deploy') {
            when {
                branch 'main'
            }
            steps {
                sh 'docker compose -f ${COMPOSE_FILE} pull'
                sh 'docker compose -f ${COMPOSE_FILE} up -d --remove-orphans'
            }
        }
    }

    post {
        success {
            echo 'BlastRadius build and deployment completed successfully.'
        }
        failure {
            echo 'BlastRadius build failed. Check logs for details.'
        }
        always {
            cleanWs()
        }
    }
}
