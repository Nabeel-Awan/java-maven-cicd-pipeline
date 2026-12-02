# Java Maven CI/CD Pipeline with Jenkins, Docker & AWS EC2

![Jenkins](https://img.shields.io/badge/Jenkins-D24939?logo=jenkins&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?logo=docker&logoColor=white)
![AWS EC2](https://img.shields.io/badge/AWS%20EC2-FF9900?logo=amazonec2&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-C71A36?logo=apachemaven&logoColor=white)
![Java 17](https://img.shields.io/badge/Java-17-007396?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-6DB33F?logo=springboot&logoColor=white)

An end-to-end CI/CD pipeline that builds a Spring Boot application with Maven, packages it as a Docker image, pushes it to Docker Hub and deploys it to an AWS EC2 instance. Each deployment runs a health check and rolls back automatically if the new version fails.

---

## Architecture

```
 ┌──────────┐   push    ┌──────────────────────────── Jenkins ────────────────────────────┐
 │Developer │ ───────▶  │  Init ─▶ Version Tag ─▶ Maven Build ─▶ Docker Build & Push ─▶ Deploy │
 └──────────┘  GitHub   └───────────────────────────────┬───────────────────┬─────────────┘
                                                        │                   │ SSH
                                                        ▼                   ▼
                                                ┌──────────────┐   ┌────────────────────┐
                                                │  Docker Hub  │──▶│   AWS EC2 (Docker) │
                                                └──────────────┘pull│ health check +     │
                                                                    │ automatic rollback │
                                                                    └────────────────────┘
```

The pipeline uses two separate AWS EC2 instances:

- **Jenkins server (EC2):** runs Jenkins, Maven and Docker. It builds the application and the Docker image.
- **Application server (EC2):** runs the application container. Jenkins deploys to it over SSH.

## Pipeline in Action

![Jenkins pipeline run](docs/images/jenkins-pipeline.png)

*A successful build (#25) with all stages green, from checkout to deploy, in 51 seconds.*

## Features

- **Pipeline as Code:** a declarative `Jenkinsfile` with stage logic split out into a reusable `script.groovy`.
- **Change detection:** the pipeline only builds and deploys when `src/` or `pom.xml` changes. Commits that touch only docs or config skip the build.
- **Automatic semantic versioning:** the image tag comes from the `pom.xml` version plus the Jenkins build number (for example `1.1.42`).
- **Containerised build:** a lightweight `amazoncorretto:17-alpine-jdk` base image runs the Spring Boot fat JAR.
- **Docker Hub registry:** every image is versioned and pushed to Docker Hub.
- **Remote deployment to AWS EC2:** Jenkins deploys over SSH using credentials stored in Jenkins.
- **Health check with automatic rollback:** the previous container is kept until the new one passes a health check. If the check fails, the old container is restored and the build is marked failed.
- **Secrets management:** Docker Hub and SSH credentials live in the Jenkins Credentials Store and never appear in the code.

## Tech Stack

| Category          | Tools                                  |
|-------------------|----------------------------------------|
| Application       | Java 17, Spring Boot 3.5               |
| Build             | Apache Maven                           |
| CI/CD             | Jenkins (Declarative Pipeline, Groovy) |
| Containerisation  | Docker                                 |
| Registry          | Docker Hub                             |
| Cloud             | AWS EC2                                |
| Version control   | Git, GitHub                            |

## Project Structure

```
.
├── Jenkinsfile                  # Declarative pipeline definition (stages)
├── script.groovy                # Stage implementations: versioning, build, push, deploy
├── Dockerfile                   # Container image for the Spring Boot app
├── pom.xml                      # Maven build configuration
└── src/main
    ├── java/com/example/Application.java
    └── resources/static/index.html
```

## Pipeline Stages

| # | Stage                   | What it does |
|---|-------------------------|--------------|
| 1 | **Init**                | Loads `script.groovy` so stage logic stays modular. |
| 2 | **Increment image tag** | Reads the version from `pom.xml` and builds a new tag `major.minor.(patch + BUILD_NUMBER)`. |
| 3 | **Build jar**           | Runs `mvn package` to produce the executable Spring Boot JAR. |
| 4 | **Build image**         | Builds the Docker image, logs in to Docker Hub with stored credentials and pushes the tagged image. |
| 5 | **Deploying**           | Connects to EC2 over SSH, pulls the new image and swaps containers. The swap includes a health check and rollback. |

Each stage first checks whether the last commit changed application code. If it did not, the stage is skipped.

## Zero-Downtime-Style Deployment & Rollback

The deploy stage runs these steps on the EC2 host:

1. Pull the new image from Docker Hub.
2. Remove any leftover backup container (`java-maven-app-old`).
3. Stop the running container and rename it to `java-maven-app-old` as a backup.
4. Start the new container on port `8080` with `--restart unless-stopped`.
5. Wait 20 seconds, then run a health check with `curl -sf http://localhost:8080`.
6. **Healthy:** delete the backup container.
   **Unhealthy:** delete the new container, rename the backup to `java-maven-app` again, start it and fail the Jenkins build.

The last working version keeps serving traffic even if a bad release reaches production.

## Getting Started

### Prerequisites

- A Jenkins server on AWS EC2 with Docker installed and the Maven tool configured as `maven-3.10`
- A Docker Hub account
- An AWS EC2 instance with Docker installed and port `8080` open in its security group

### Jenkins Credentials

| ID                | Type                          | Purpose                    |
|-------------------|-------------------------------|----------------------------|
| `docker-hub-repo` | Username with password        | Push and pull Docker images |
| `ec2-ssh-key`     | SSH username with private key | SSH access to the EC2 host |

### Setup

1. Fork or clone this repository.
2. Set `EC2_HOST` in the `Jenkinsfile` to your EC2 public IP.
3. Set the image name in `script.groovy` (`<your-dockerhub-user>/java-maven-app`).
4. In Jenkins, create a **Pipeline** (or Multibranch Pipeline) job that points at this repository.
5. Push a change under `src/`, then start the job with **Build Now**. The pipeline builds, pushes and deploys the app.
6. Open `http://<EC2_PUBLIC_IP>:8080`.

### Run Locally

```bash
mvn package
docker build -t java-maven-app .
docker run -p 8080:8080 java-maven-app
# open http://localhost:8080
```

## Future Improvements

- Trigger builds automatically with GitHub webhooks
- Add unit tests and a SonarQube quality gate stage
- Provision the EC2 infrastructure with Terraform
- Use a dedicated Spring Boot Actuator `/health` endpoint for health checks
- Move to Docker Compose or Kubernetes for orchestration
- Send build notifications to Slack or email

## Author

**Nabeel Ahmed Awan**
GitHub: [@Nabeel-Awan](https://github.com/Nabeel-Awan)
