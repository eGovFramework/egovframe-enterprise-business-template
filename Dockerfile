# syntax=docker/dockerfile:1.7
#########################################################
# 목적 : egovframe-enterprise-business-template WAR 를 구동하는 도커 이미지 생성 (멀티 스테이지 빌드)
#   1단계(build)   : Maven 으로 WAR 빌드 (사전에 mvn package 불필요)
#   2단계(runtime) : Tomcat 10.1(JDK 17) 에 WAR 배포, root 가 아닌 계정(UID/GID 1000)으로 구동
#   컨텍스트 경로 : /egovframe-enterprise-business-template (WAR 파일명)
#   기본 DB      : HSQL 인메모리 (MySQL 은 docker-compose.mysql.yml 로 선택 적용)
# 실행방법 : 프로젝트 루트디렉토리에서(Dockerfile 경로) 아래 명령어 실행
# (명령어) docker build -t egovframe-enterprise-business-template:5.1.0 .
# 접속 URL : http://localhost:8080/egovframe-enterprise-business-template/
#########################################################

# ---------- Build ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace

COPY pom.xml ./
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -ntp dependency:go-offline

COPY src ./src
# 내장 HSQL DB 초기화 스크립트 (pom.xml 에서 classpath:/db/hsql 로 패키징)
COPY DATABASE/hsql ./DATABASE/hsql
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -ntp -DskipTests -Dmaven.javadoc.skip=true -Dpmd.skip=true package && \
    cp target/*.war /workspace/app.war

# ---------- Runtime ----------
# 베이스 이미지 : tomcat 10.1-jdk17-temurin (Jakarta EE 10, Servlet 5.0 앱 하위 호환)
FROM tomcat:10.1-jdk17-temurin AS runtime

LABEL org.opencontainers.image.title="egovframe-enterprise-business-template" \
      org.opencontainers.image.version="5.1.0" \
      org.opencontainers.image.url="https://www.egovframe.go.kr" \
      org.opencontainers.image.licenses="Apache-2.0"

# root 가 아닌 전용 계정(UID/GID 1000)으로 구동 (k8s runAsUser 와 동일)
# 첨부파일 경로(Globals.fileStorePath = /upload/ebt) 도 같은 계정 소유로 생성
# (Ubuntu 24.04 기반 이미지의 기본 계정 ubuntu(1000) 가 있으면 제거 후 생성)
RUN if id -u ubuntu >/dev/null 2>&1; then userdel ubuntu; fi \
    && groupadd --system --gid 1000 tomcat && useradd --system --uid 1000 --gid tomcat --no-create-home tomcat \
    && mkdir -p /upload/ebt \
    && chown -R tomcat:tomcat /usr/local/tomcat /upload

WORKDIR /usr/local/tomcat
COPY --from=build --chown=1000:1000 /workspace/app.war /usr/local/tomcat/webapps/egovframe-enterprise-business-template.war
USER 1000:1000

ENV TZ=Asia/Seoul \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"

# 웹서버 포트
EXPOSE 8080

# 헬스체크 (로그인 화면으로 리다이렉트되므로 -L 로 최종 응답 확인)
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
  CMD curl -fsSL -o /dev/null http://127.0.0.1:8080/egovframe-enterprise-business-template/ || exit 1

# 컨테이너 시작 시 Tomcat 구동
ENTRYPOINT ["catalina.sh","run"]
