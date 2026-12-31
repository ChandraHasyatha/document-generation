pipeline {
    agent any

    options {
        timestamps()
        disableConcurrentBuilds()
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        stage('Frontend Tests and Build') {
            steps {
                dir('frontend') {
                    bat 'npm ci'
                    bat 'npm test'
                    bat 'npm run build'
                }
            }
        }

        stage('Backend Tests and Coverage') {
            steps {
                bat '.\\mvnw.cmd clean verify'
            }
        }

        stage('PIT Mutation Testing') {
            steps {
                bat '.\\mvnw.cmd -Dpit=true org.pitest:pitest-maven:mutationCoverage'
            }
        }
    }

    post {
        always {
            junit allowEmptyResults: true,
                  testResults: 'target/surefire-reports/*.xml'

            archiveArtifacts allowEmptyArchive: true,
                artifacts: 'target/site/jacoco/**, target/pit-reports/**, frontend/dist/**'
        }

        success {
            echo 'All frontend, backend, coverage and mutation checks passed.'
        }

        failure {
            echo 'Pipeline failed. Check the stage logs for details.'
        }
    }
}