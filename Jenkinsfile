pipeline
    ageny any
    tools {
        maven 'maven-3.10'
    }
    stages {
        stage("Build jar") {
            steps {
                script{
                    echo 'Building the application..'
                    sh 'mvn package'
                }
            }
        }
          stage("Build image") {
            steps {
                script{
                    echo 'Building the docker image..'
                    withCredentials{[usernamePassword(credentialsID 'docker-hub-repo', passwordVariable: 'PASS', usernameVariable: 'USER')]} {
                        sh 'docker build -t nabeelawan10/java-maven-app:1.0 .'
                        sh 'echo $PASS | docker login -u $USER --password-stdin'
                        sh 'docker push nabeelawan10/java-maven-app:1.0'
                    }

                }
            }
        }
        stage("Depoy") {
            steps { 
                script{
                    echo 'Deploying the application...'
                }
            }
        }
    }