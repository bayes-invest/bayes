---
description: domain 모듈의 엔티티, 값 객체, 포트 작성 규칙
paths:
  - "backend/src/main/java/bayes/domain/**"
---

# Domain

## 알아도 되는 것, 몰라야 하는 것

- 허용: `jakarta.persistence` (JPA 표준 애노테이션), `common`, Lombok(컴파일 때만 쓰이고 `@lombok.Generated` 표시만 남는다)
- 금지: Spring Web, HTTP 클라이언트, Spring Data, client 모듈, 다른 모듈 (골격 이후 ArchUnit이 막는다)
- 명세 초안과의 차이는 OQ-02

## 엔티티

- `@Entity` + `@Getter` + `@NoArgsConstructor(access = AccessLevel.PROTECTED)`, 생성은 정적 팩토리 (`common.md`)
- 공통 부모(`BaseEntity`)를 두지 않는다
- 테이블명과 컬럼명은 `@Table`, `@Column(name = "snake_case")`로 항상 명시한다
- enum 컬럼은 `@Enumerated(EnumType.STRING)`. ORDINAL 금지. 값은 마이그레이션의 CHECK 제약과 일치시킨다
- 자연키가 있는 엔티티는 `@GeneratedValue` 없이 팩토리에서 키를 받는다
- JSONB 컬럼은 유형별 `record`로 매핑하고, `Map<String, Object>`를 domain 밖으로 내보내지 않는다

## 관계

JPA 연관관계 매핑(`@ManyToOne`, `@OneToMany` 등)을 쓰지 않는다. 다른 엔티티는 ID 값으로만 참조하고, 필요하면 저장소에서 다시 조회한다.

```java
@Column(name = "chat_id", nullable = false)
private Long chatId;   // Subscriber를 객체로 들고 있지 않는다
```

## 상태 변경

- setter 없이 의도를 드러내는 메서드로 바꾼다: `disclosure.classify(type, parseResult)`, `sendLog.markSent(clock)`, `subscriber.stop(clock)`
- 상태 필드는 enum이고, **어떤 상태에서 어떤 상태로 갈 수 있는지를 enum이 가진다.** 허용되지 않은 전이는 `BayesException`
- 값 검증(필수 값, 범위)은 팩토리와 상태 변경 메서드 안에서 한다. 서비스가 엔티티 필드로 판단하지 않는다
- 상태 목록 자체는 추적표를 따른다

## 시각 필드

- **판단에 쓰이는 시각**(수집 시각, 발송 시각, 중지 시각 등 로직이 읽는 값): 팩토리나 상태 변경 메서드가 `Clock`을 받아 채운다
- **기록용 시각**(`created_at`, `updated_at`처럼 로직이 읽지 않는 값): DB 기본값에 맡긴다
- `@CreationTimestamp`, `@UpdateTimestamp`, JPA Auditing 기본 시각 제공자는 쓰지 않는다. 시스템 시계를 직접 읽어 고정 시계 테스트를 무력화한다

## 포트

- 외부 세계와의 경계는 domain의 `port/` 인터페이스로 둔다 (저장소, 외부 API, 메시지 발송)
- 시그니처는 도메인 타입으로만 말한다. 외부 필드명, HTTP 상태, DB 행 모양이 보이면 안 된다
- 계약(예외 대신 결과값 등)은 한 줄 Javadoc으로 남긴다
- 구현은 persistence와 client 모듈에, 연결은 앱의 설정 클래스에
