pipeline {
    agent any

    environment {
        GIT_URL = "https://lab.ssafy.com/s14-final/S14P31B108.git"
        GIT_CREDENTIAL_ID = "gitlab-clone-token"
    }

    stages {
        stage('1. Git Checkout') {
            steps {
                echo "🚀 깃랩에서 소스 코드를 가져오는 중..."
                git branch: 'master', credentialsId: "${GIT_CREDENTIAL_ID}", url: "${GIT_URL}"
            }
        }

        stage('2. Backend Build Test') {
            when {
                changeset "back-end/**"
            }
            steps {
                dir('back-end') {
                    echo "============================================="
                    echo "🛠️ [Step 1] Gradle 실행 권한 부여"
                    echo "============================================="
                    sh 'chmod +x ./gradlew'
                    
                    echo "============================================="
                    echo "🐳 [Step 2] Docker 이미지 빌드 시작"
                    echo "============================================="
                    sh 'docker build --progress=plain -t bbaekkom-backend:test .'
                    
                    echo "============================================="
                    echo "✅ [Step 3] 빌드 결과 확인"
                    echo "============================================="
                    sh 'docker images | grep bbaekkom-backend'
                }
            }
        }
    }

    post {
        success {
            echo "🎉 [SUCCESS] 백엔드 CI 파이프라인 통과!"
        }
        failure {
            echo "🚨 [FAILURE] 빌드 실패! 로그를 확인해주세요."
        }
    }
}