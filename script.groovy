def hasAppChanges() {
    def changedFiles = sh(script: 'git diff --name-only HEAD~1 HEAD || true', returnStdout: true).trim()
    if (!changedFiles) {
        return false
    }
    return changedFiles.split('\n').any { it.startsWith('src/') || it == 'pom.xml' }
}

def incrementImageTag() {
    if (!hasAppChanges()) {
        echo 'No changes in src/ or pom.xml, skipping image tag increment...'
        return
    }
    echo 'Incrementing Docker image tag...'
    def pom = readFile('pom.xml')
    def version = pom.split('<version>')[1].split('</version>')[0].replace('-SNAPSHOT', '').trim()
    def parts = version.tokenize('.')
    def major = parts[0]
    def minor = parts[1]
    def patch = parts[2].toInteger() + env.BUILD_NUMBER.toInteger()
    env.IMAGE_TAG = "${major}.${minor}.${patch}"
    env.IMAGE_NAME = "nabeelawan10/java-maven-app:${env.IMAGE_TAG}"
    echo "New image tag: ${env.IMAGE_NAME}"
}

def buildJar() {
    if (!hasAppChanges()) {
        echo 'No changes in src/ or pom.xml, skipping jar build...'
        return
    }
    echo 'Building the application..'
    sh 'mvn package'
}

def buildImage() {
    if (!hasAppChanges()) {
        echo 'No changes in src/ or pom.xml, skipping image build...'
        return
    }
    echo "Building the docker image ${env.IMAGE_NAME}..."
    withCredentials([usernamePassword(credentialsId: 'docker-hub-repo', passwordVariable: 'PASS', usernameVariable: 'USER')]) {
        sh "docker build -t ${env.IMAGE_NAME} ."
        sh 'echo $PASS | docker login -u $USER --password-stdin'
        sh "docker push ${env.IMAGE_NAME}"
    }
}

def deploying() {
    if (!hasAppChanges()) {
        echo 'No changes in src/ or pom.xml, skipping deployment...'
        return
    }
    echo "Deploying ${env.IMAGE_NAME}..."
    withCredentials([
        sshUserPrivateKey(credentialsId: 'ec2-ssh-key', keyFileVariable: 'SSH_KEY', usernameVariable: 'EC2_USER'),
        usernamePassword(credentialsId: 'docker-hub-repo', passwordVariable: 'PASS', usernameVariable: 'USER')
    ]) {
                sh '''
            ssh -i "$SSH_KEY" -o StrictHostKeyChecking=no "$EC2_USER@$EC2_HOST" "
                echo '$PASS' | docker login -u '$USER' --password-stdin &&
                docker pull $IMAGE_NAME &&
                (docker rm -f java-maven-app-old || true) &&
                (docker stop java-maven-app || true) &&
                (docker rename java-maven-app java-maven-app-old || true) &&
                docker run -d --name java-maven-app --restart unless-stopped -p 8080:8080 $IMAGE_NAME &&
                sleep 20 &&
                (curl -sf http://localhost:8080 > /dev/null && (docker rm java-maven-app-old || true) || (echo 'Health check failed, 
                rolling back' && docker rm -f java-maven-app && docker rename java-maven-app-old java-maven-app && docker start java-maven-app && exit 1))
            "
        '''
    }
}

return this
