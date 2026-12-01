def gv

pipeline {
    agent any
    tools {
        maven 'maven-3.10'
    }
    environment {
        EC2_HOST = '13.250.55.108'
    }
    stages {
        stage("init") {
            steps {
                script {
                    gv = load "script.groovy"
                }
            }
        }
        stage("Increment image tag") {
            steps {
                script {
                    gv.incrementImageTag()
                }
            }
        }
        stage("Build jar") {
            steps {
                script {
                    gv.buildJar()
                }
            }
        }
        stage("Build image") {
            steps {
                script {
                    gv.buildImage()
                }
            }
        }
        stage("Deploying") {
            steps {
                script {
                    gv.deploying()
                }
            }
        }
    }
}
