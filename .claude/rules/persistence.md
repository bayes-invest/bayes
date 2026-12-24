---
description: persistence 모듈의 저장소 구현, JPA, QueryDSL, JDBC 쿼리 작성 규칙
paths:
  - "backend/src/main/java/bayes/persistence/**"
---

# Persistence

domain의 저장소 포트를 구현하는 모듈이다 (OQ-03). PostgreSQL과 Redis 포트 구현을 함께 둔다 (ADR-0006). messaging을 참조하지 않는다.

```
domain/       DisclosureRepository                              ← 포트
persistence/  DisclosureJpaRepository extends JpaRepository     ← Spring Data (이 모듈 안에서만)
              JpaDisclosureRepository implements DisclosureRepository
              JdbcTypeStatRepository implements TypeStatRepository
```

## 방식 나누기

- **상태를 가진 데이터** (건별로 읽고 바꾸는 것): JPA
- **대량이거나 집계인 데이터** (upsert, 윈도 함수, 파티션 테이블): `NamedParameterJdbcTemplate`
- Spring Data 인터페이스와 JDBC 구현은 이 모듈 밖으로 나가지 않는다. 모듈은 포트만 안다

## JPA 조회

- `findById`, 조건 하나짜리 조회: Spring Data 메서드 이름 쿼리
- 그 밖의 JPA 조회: QueryDSL (OpenFeign 포크, OQ-05). 문자열 JPQL `@Query`는 쓰지 않는다
- 동적 조건은 `BooleanExpression`을 돌려주는 private 메서드로 조합하고, 조건 값이 null이면 `null`을 돌려 조건을 생략한다
  ```java
  private BooleanExpression typeEq(DisclosureType type) {
      return type == null ? null : disclosure.type.eq(type);
  }
  ```
- Q타입은 이 모듈에서만 생성한다

## JDBC

- SQL은 구현 클래스 옆 `sql/` 상수 클래스에 텍스트 블록으로 둔다
- 파라미터는 이름 기반(`:stockCode`)만. 문자열 연결로 SQL을 만들지 않는다
- 최상위 절(`WITH`, `SELECT`, `INSERT INTO`, `VALUES`, `UPDATE`, `SET`, `FROM`, `JOIN`, `WHERE`, `GROUP BY`, `HAVING`, `ORDER BY`, `ON CONFLICT`, `DO UPDATE SET`, `RETURNING`)마다 줄을 바꾼다. 괄호 안 서브쿼리는 예외

## 중복 방지 저장

"있는지 조회한 뒤 없으면 저장" 패턴을 쓰지 않는다. 두 인스턴스가 같은 시점에 조회하면 둘 다 없다고 판단한다.
`INSERT ... ON CONFLICT DO NOTHING`의 영향 행 수로 판단한다.

```java
boolean inserted = jdbc.update(INSERT_IF_ABSENT, params) == 1;
```
