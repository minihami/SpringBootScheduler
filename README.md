# SpringBootScheduler

회원이 일정을 등록하고, 연결을 서로 수락한 회원끼리 일정을 공유하는 Spring Boot 애플리케이션입니다.

## 프로젝트 목표

- 회원 가입과 로그인
- 인증된 회원의 일정 등록, 조회, 수정, 삭제
- 회원 간 연결 요청과 수락·거절·해제
- 연결을 수락한 회원끼리는 일정을 기본 공유
- 숨기고 싶은 일정만 연결 회원에게 비공개
- 개발 초기에는 H2 인메모리 DB 사용, 이후 MySQL로 전환

## 기술 구성 계획

| 영역 | 계획 |
| --- | --- |
| 애플리케이션 | Spring Boot |
| 인증·인가 | Spring Security |
| 데이터 접근 | Spring Data JPA |
| 개발 데이터베이스 | H2 인메모리 |
| 추후 데이터베이스 | MySQL |
| 스키마 변경 관리 | 초기 개발 후 Flyway 도입 검토 |

## 데이터 모델 초안

### `Member`

`id`, `email`(유일), `passwordHash`, `name`, `createdAt`, `updatedAt`을 가집니다. 비밀번호 원문은 저장하지 않습니다.

### `MemberConnection`

요청자와 수신자를 구분하고 두 회원 ID를 오름차순으로 정렬한 쌍에 유일성 제약을 둡니다.
대기 중인 요청(`PENDING`)은 수신자가 수락(`ACCEPTED`)하거나 거절(`REJECTED`)하고, 요청자가 취소(`CANCELED`)할 수 있습니다.
수락 후에는 어느 쪽이든 연결을 해제(`DISCONNECTED`)할 수 있습니다. 거절·취소·해제 후 다시 요청하면 같은 행에서 요청 방향과 요청 시각을 갱신하고 응답 시각을 초기화합니다.

### `Schedule`

`id`, `owner`, `title`, `description`, `startsAt`, `endsAt`, `visibility`, `createdAt`, `updatedAt`을 가집니다. `visibility`는 `SHARED`가 기본값이며 `HIDDEN`이면 소유자만 조회할 수 있습니다. 종료 시각은 시작 시각보다 뒤여야 합니다.

일정은 UTC 기준으로 저장하고 화면에서 사용자 시간대로 변환하는 방식을 권장합니다. 숨김은 연결된 모든 회원에게 적용합니다. 특정 회원에게만 숨기는 기능이 필요해지면 일정과 회원을 연결하는 숨김 예외 테이블을 추가할 수 있습니다.

## 권한 규칙 초안

- 소유자는 자신의 일정을 조회·수정·삭제할 수 있습니다.
- 연결을 수락한 회원은 상대의 `SHARED` 일정을 조회할 수 있습니다.
- `HIDDEN` 일정은 연결 회원에게 노출되지 않습니다.
- 공유받은 회원은 일정 수정·삭제 권한이 없습니다.
- 연결을 해제하면 상대 회원은 이후 해당 회원의 공유 일정을 조회할 수 없습니다.

## 개발 단계

1. Spring Boot 프로젝트와 H2 인메모리 데이터베이스 설정
2. 회원 엔티티, 회원 가입, 로그인 및 인증·인가 구현
3. 회원 연결과 일정 엔티티 및 API 구현
4. 일정 숨김 설정과 접근 권한 검사 구현
5. API 사용법과 실행 설정 문서화
6. MySQL 전환 시 연결 설정과 드라이버를 추가하고 스키마 마이그레이션 적용

## 현재 구현

- Gradle 기반 Spring Boot 애플리케이션 (Java 25)
- H2 인메모리 DB와 JPA 설정
- `Member`, `MemberConnection`, `Schedule` 엔티티 및 저장소
- 기본 로그인 화면: `GET /`
- 로그인 제출: `POST /login` (이메일과 비밀번호)
- 로그인 후 내 일정 페이지: `GET /schedules`
- 회원 연결 관리 화면 및 이메일 검색, 연결 요청과 응답, 연결 해제
- 일정 등록·수정·삭제와 공개/숨김 설정
- Thymeleaf 회원 가입 화면: `GET /signup`
- Thymeleaf 회원 가입 제출: `POST /signup`
- 회원 가입 API: `POST /api/members`
- 회원 이메일 중복 확인, 입력값 검증, BCrypt 비밀번호 해시 저장

## 회원 연결 사용법

로그인 후 내 일정에서 **회원 연결**을 선택합니다. 상대방의 가입 이메일 전체를 검색하고 연결 요청을 보냅니다.
다른 브라우저나 시크릿 창에서 상대방으로 로그인하면 받은 요청을 수락하거나 거절할 수 있습니다.
현재는 연결된 회원 목록까지 제공하며 상대방의 일정 조회와 알림은 추후 구현할 예정입니다.

| 경로 | 기능 |
| --- | --- |
| `GET /connections` | 받은 요청, 보낸 요청, 연결된 회원 조회 |
| `GET /connections/search?email=...` | 대소문자 구분 없이 이메일로 검색 |
| `POST /connections/request` | email 폼 필드로 연결 요청 |
| `POST /connections/{id}/accept`, `POST /connections/{id}/reject` | 받은 요청 수락 또는 거절 |
| `POST /connections/{id}/cancel` | 보낸 요청 취소 |
| `POST /connections/{id}/disconnect` | 연결 해제 |

`{id}`는 연결 레코드 ID입니다. 모든 변경 요청에는 CSRF 토큰이 필요합니다.

## 코드 구조

```text
src/main/java/com/example/scheduler/
├── controller/   # HTTP 요청 처리, API 및 Thymeleaf 페이지 컨트롤러
├── model/        # JPA 엔티티와 도메인 상태
│   └── dto/      # API 요청·응답 객체
├── repository/   # Spring Data JPA 저장소
├── service/      # 회원가입 등 애플리케이션 로직
├── view/form/    # HTML 폼 바인딩 객체
└── config/       # 보안과 애플리케이션 설정

src/main/resources/templates/  # Thymeleaf 화면
```

회원 가입 요청 예시:

```json
{
  "email": "member@example.com",
  "password": "change-this-password",
  "name": "홍길동"
}
```

성공하면 `201 Created`와 회원 ID, 이메일, 이름, 가입 시각을 반환합니다. 응답에는 비밀번호나 해시를 포함하지 않습니다. 중복 이메일은 `409 Conflict`로 응답합니다.

## H2 인메모리 데이터베이스

Spring Boot 애플리케이션이 실행될 때 H2 데이터베이스가 함께 초기화됩니다. 기본적인 인메모리 설정에서는 애플리케이션이 종료되면 데이터가 사라지고, 다시 실행하면 빈 데이터베이스가 만들어집니다. H2는 개발용으로 사용하며, MySQL 전환을 고려해 DB별 고유 SQL 사용을 최소화합니다.

예정 설정 예시:

```properties
spring.datasource.url=jdbc:h2:mem:scheduler
spring.datasource.driver-class-name=org.h2.Driver
spring.datasource.username=sa
spring.datasource.password=

spring.jpa.hibernate.ddl-auto=update
spring.h2.console.enabled=true
```

H2 콘솔은 개발 중 데이터 확인용입니다. 기본 경로는 `/h2-console`이며, 운영 환경에서는 비활성화해야 합니다. `ddl-auto=update`는 개발 초기 편의를 위한 설정으로, 스키마 변경 이력을 관리할 때는 Flyway 등 마이그레이션 도구를 사용하는 방향을 권장합니다.

## 통합 테스트

프로젝트 루트에서 Windows는 `.\gradlew.bat test`, macOS/Linux는 `bash gradlew test`로 실행합니다.
테스트는 임의의 로컬 포트에서 서버를 시작하고 별도 H2 인메모리 DB를 사용합니다.
회원가입 폼과 API, 로그인·로그아웃, 일정 등록·조회·수정·삭제, 숨김 설정, 입력 검증과 접근 권한을 HTTP 요청으로 확인합니다.
실행 결과는 `build/reports/tests/test/index.html`에서 확인할 수 있습니다.

## 실행

JDK 25가 설치된 환경에서 프로젝트 루트에서 실행합니다. Gradle Wrapper가 지정된 Gradle 버전을 사용하므로 Gradle을 별도로 설치할 필요가 없습니다.

```powershell
.\gradlew.bat bootRun
```

macOS/Linux에서는 `./gradlew bootRun`을 실행합니다. H2 콘솔은 `http://localhost:8080/h2-console`에서 열 수 있습니다. JDBC URL은 `jdbc:h2:mem:scheduler`, 사용자명은 `sa`, 비밀번호는 빈 값입니다.

기본 로그인 화면은 `http://localhost:8080/`, 회원 가입 화면은 `http://localhost:8080/signup`에서 사용할 수 있습니다. 로그인하면 `http://localhost:8080/schedules`로 이동합니다.
