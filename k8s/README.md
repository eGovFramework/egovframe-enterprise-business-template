# egovframe-enterprise-business-template — 컨테이너/쿠버네티스 운영 안내

## 사전 요구 사항

| 도구 | 최소 버전 | 용도 |
|------|-----------|------|
| Docker | 24 이상 | 이미지 빌드 및 Compose 실행 |
| kubectl | 1.27 이상 | 쿠버네티스 배포 |
| (선택) minikube / Docker Desktop / kind | — | 로컬 클러스터 |

| 항목 | 값 |
|------|----|
| 리소스명(Deployment/Service/이미지/컨테이너) | `egovframe-enterprise-business-template` |
| MySQL 리소스명(선택) | `egovframe-enterprise-business-template-mysql` |
| 컨텍스트 경로 | `/egovframe-enterprise-business-template` |
| 컨테이너 포트 | `8080` |
| NodePort | `30080` |
| 기본 DB | HSQL 인메모리 (MySQL 8.4 선택) |

| 파일 | 내용 |
|------|------|
| `Dockerfile` | 멀티 스테이지 빌드 (Maven → Tomcat 10.1 / JDK 17), non-root(UID/GID 1000), HEALTHCHECK |
| `docker-compose.yml` | 앱 단독 실행 (HSQL) |
| `docker-compose.mysql.yml` | MySQL 연동 시 함께 지정하는 오버레이 |
| `k8s/deployment.yml`, `k8s/service.yml` | 앱 Deployment / Service(NodePort) |
| `k8s/mysql/` | MySQL PVC·Deployment·Service, 앱 DB 접속정보 패치(`app-mysql-patch.yml`) |

---

## 1. 이미지 빌드

```bash
# 프로젝트 루트에서 실행
docker build -t egovframe-enterprise-business-template:5.1.0 .
```

멀티 스테이지 빌드로 Maven WAR 빌드 → 실행 이미지(Tomcat 10.1 / JDK 17)를 순서대로 생성합니다.  
빌드 캐시(`/root/.m2`)를 활용하려면 BuildKit을 활성화(`DOCKER_BUILDKIT=1`)하세요.  
ARM(예: Apple Silicon)에서 amd64 클러스터용으로 빌드할 때는 `docker buildx build --platform linux/amd64,linux/arm64 ...` 를 사용합니다.

---

## 2. Docker Compose로 로컬 실행

### 2-1. 기본 (HSQL 인메모리)

```bash
# 실행
docker compose up -d --build

# 로그 확인
docker compose logs -f

# 중지 및 컨테이너 삭제 (볼륨까지 삭제 : -v)
docker compose down
```

접속: http://localhost:8080/egovframe-enterprise-business-template/ (관리자 `admin` / `1`)

### 2-2. MySQL 8.4 연동

```bash
echo 'MYSQL_ROOT_PASSWORD=<root 비밀번호>' > .env   # 필수, 그 외 아래 표의 변수도 .env 에 지정 가능
docker compose -f docker-compose.yml -f docker-compose.mysql.yml up -d --build

# 중지 / 볼륨(mysql-data, upload-data)까지 삭제해 초기화
docker compose -f docker-compose.yml -f docker-compose.mysql.yml down -v
```

- 최초 기동 시(볼륨이 비어 있을 때) `DATABASE/mysql` 의 DDL·DML 이 자동 적재됩니다.
- 앱은 `GLOBALS_*` 환경변수로 MySQL 에 접속하며 `globals.properties` 값보다 우선합니다 (`Globals.DbType` → `GLOBALS_DBTYPE`).
- MySQL 포트는 호스트의 `127.0.0.1:3306` 에만 공개됩니다.
- 기존 MySQL 8.0 볼륨은 8.4 가 기동 시 자동 업그레이드하며 되돌릴 수 없으므로 먼저 백업합니다.

| 환경 변수 | 기본값 | 설명 |
|-----------|--------|------|
| `APP_VERSION` | `5.1.0` | 빌드/실행할 이미지 태그 |
| `JAVA_OPTS` | `-Xms256m -Xmx512m -XX:+ExitOnOutOfMemoryError` | JVM 옵션 |
| `MYSQL_VERSION` | `8.4` | MySQL 이미지 태그 (MySQL 연동 시) |
| `MYSQL_DATABASE` / `MYSQL_USER` / `MYSQL_PASSWORD` | `ebt` / `ebt` / `ebt01` | DB 접속정보 (MySQL 연동 시) |
| `MYSQL_ROOT_PASSWORD` | — (필수) | MySQL root 비밀번호 (MySQL 연동 시) |

헬스 확인:
```bash
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/egovframe-enterprise-business-template/uat/uia/egovLoginUsr.do
```

---

## 3. 쿠버네티스 배포

### 3-1. 이미지 준비

`k8s/deployment.yml`의 `image` 값을 실제 레지스트리 경로로 변경합니다.

```yaml
# 예시
image: ghcr.io/<org>/egovframe-enterprise-business-template:5.1.0
```

로컬 클러스터는 환경에 따라 이미지를 적재합니다.

| 환경 | 이미지 적재 |
|------|-------------|
| minikube | `minikube image load egovframe-enterprise-business-template:5.1.0` |
| kind | `kind load docker-image egovframe-enterprise-business-template:5.1.0` |
| Docker Desktop | 별도 적재 불필요 (로컬 Docker 이미지 그대로 사용) |

> **참고**
> - 기본 구성은 HSQL 인메모리를 사용하므로 Pod 재시작 시 데이터가 초기화되고, Pod 간 데이터가 공유되지 않습니다. 외부 DB 연동 전까지 `replicas: 1`을 유지하세요.
> - 첨부파일(`/upload`)은 `emptyDir` 이므로 운영에서는 PVC 로 교체합니다 (`replicas` 2 이상은 `ReadWriteMany` 스토리지 필요).
> - 컨테이너는 root 가 아닌 계정(UID/GID 1000)으로 실행됩니다 (Dockerfile `USER`, deployment.yml `securityContext`).

### 3-2. 매니페스트 적용 (기본 : HSQL)

```bash
kubectl apply -f k8s/service.yml
kubectl apply -f k8s/deployment.yml
```

### 3-3. (선택) MySQL 연동

```bash
# 1) 비밀번호 Secret : password 는 MySQL 사용자(ebt) 비밀번호이자 앱 GLOBALS_PASSWORD
kubectl create secret generic egovframe-enterprise-business-template-mysql \
  --from-literal=root-password=<root_비밀번호> \
  --from-literal=password=<ebt_비밀번호>

# 2) 초기 스키마/데이터 ConfigMap : 파일명 순서로 실행되므로 DDL(01) → DML(02) 순으로 키 지정
kubectl create configmap egovframe-enterprise-business-template-mysql-initdb \
  --from-file=01_ddl.sql=DATABASE/mysql/all_ebt_ddl_mysql.sql \
  --from-file=02_data.sql=DATABASE/mysql/all_ebt_data_mysql.sql

# 3) MySQL 배포
kubectl apply -f k8s/mysql/mysql-pvc.yml
kubectl apply -f k8s/mysql/mysql-service.yml
kubectl apply -f k8s/mysql/mysql-deployment.yml

# 4) 앱을 MySQL 접속으로 전환 (DB 대기 initContainer + GLOBALS_* 환경변수 추가)
kubectl patch deployment egovframe-enterprise-business-template --patch-file k8s/mysql/app-mysql-patch.yml
```

외부(클러스터 밖) MySQL 을 쓰려면 3) 을 생략하고 `app-mysql-patch.yml` 의 `GLOBALS_URL`·`GLOBALS_USERNAME`, initContainer 의 호스트를 해당 DB에 맞게 수정합니다 (이미지 재빌드 불필요).

### 3-4. 배포 상태 확인

```bash
# Pod 상태
kubectl get pods -l app.kubernetes.io/name=egovframe-enterprise-business-template

# Deployment 롤아웃 완료 대기
kubectl rollout status deployment/egovframe-enterprise-business-template

# 전체 확인
kubectl get all -l app.kubernetes.io/part-of=egovframe-template
```

---

## 4. 접속

### NodePort (service.yml 기준)

service.yml은 `type: NodePort`, `nodePort: 30080`로 설정되어 있습니다.  
클러스터 내부에서는 `egovframe-enterprise-business-template:8080`으로 접근할 수 있습니다.

| 환경 | 접속 URL |
|------|----------|
| minikube | `http://<minikube INTERNAL-IP>:30080/egovframe-enterprise-business-template/` (`kubectl get nodes -o wide` 로 INTERNAL-IP 확인) |
| Docker Desktop / kind | `http://localhost:30080/egovframe-enterprise-business-template/` |

> Apple Silicon Mac 에서 minikube + docker driver 를 사용하면 NodePort 로 연결되지 않을 수 있습니다.
> 이 경우 `minikube service egovframe-enterprise-business-template` 으로 로컬 터널을 구성하거나 아래 포트 포워딩을 사용합니다.

### 포트 포워딩 (개발/테스트 용)

```bash
kubectl port-forward service/egovframe-enterprise-business-template 8080:8080
```

접속: http://localhost:8080/egovframe-enterprise-business-template/

---

## 5. 헬스체크 확인

```bash
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/egovframe-enterprise-business-template/uat/uia/egovLoginUsr.do
```

정상 응답 : HTTP 200 (로그인 화면)

| 구분 | 경로 | 설정 |
|------|------|------|
| Docker HEALTHCHECK | `/egovframe-enterprise-business-template/` (리다이렉트 추적) | interval 30s, start-period 90s |
| k8s startupProbe | `/egovframe-enterprise-business-template/uat/uia/egovLoginUsr.do` | period 5s × 60 (최대 5분) |
| k8s readinessProbe | 〃 | period 10s |
| k8s livenessProbe | 〃 | period 20s |

Pod가 `Running` 상태이고 `READY` 열이 `1/1`이면 정상입니다.

---

## 6. 삭제

```bash
kubectl delete -f k8s/deployment.yml
kubectl delete -f k8s/service.yml

# MySQL 연동 시
kubectl delete -f k8s/mysql/mysql-deployment.yml -f k8s/mysql/mysql-service.yml -f k8s/mysql/mysql-pvc.yml
kubectl delete secret egovframe-enterprise-business-template-mysql
kubectl delete configmap egovframe-enterprise-business-template-mysql-initdb
```

> 이전 버전 매니페스트(리소스명 `egov-ebt`, `egov-ebt-mysql`, `mysql`)로 배포한 경우 이름이 달라 자동으로 대체되지 않으므로,
> 먼저 `kubectl delete deployment egov-ebt egov-ebt-mysql`, `kubectl delete service egov-ebt mysql`,
> `kubectl delete pvc mysql-data` (데이터 백업 후), `kubectl delete secret egov-ebt-mysql`, `kubectl delete configmap egov-ebt-mysql-initdb` 로 정리한 뒤 다시 적용합니다.
