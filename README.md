# Expense Voucher Sample (Java, Spring Boot, MyBatis)

경비전표 시스템의 작은 예제입니다. 직원이 경비를 올리면 전표(차변·대변)가 만들어지고,
승인을 거쳐 회계 시스템에 전기됩니다. 영수증 OCR 초안과 일일 모니터링도 있습니다.
회계 실무를 단순화한 학습용이며, 실제 회사의 계정 코드나 규정이 아닙니다.

## 무엇을 보여 주나

| 영역 | 내용 |
|---|---|
| 도메인 규칙 | 차변=대변 검증, 부가세 규칙, 상태 전이, 승인 한도, 본인 승인 금지 |
| 중복 방지 | 영수증 키(업체·일자·금액·번호)로 확인하고 DB 유일 제약으로 한 번 더 막음 |
| OCR | 영수증을 읽어 초안을 만들고 사람이 확인해야 할 이유를 알려 줌. 자동 저장은 하지 않음 |
| 전기 실패 처리 | 회계 시스템 장애는 오류로 던지지 않고 `POST_FAILED`로 저장. 재시도 가능 |
| 운영 | 일일 리포트(상태별 건수, 오래 대기한 전표, 전기 실패 목록) |
| 구조 | 도메인, 포트(인터페이스), 어댑터(MyBatis, 가짜 OCR, 가짜 회계), 서비스, 웹 |
| 테스트 | JUnit 5. 도메인, 서비스, MyBatis+H2, HTTP(MockMvc) |

OCR과 회계 시스템은 가짜 구현입니다. 실제 서비스로 바꿀 자리는 `port` 패키지의 인터페이스입니다.

## 실행

Java 17 이상과 Maven이 필요합니다.

```
mvn test
mvn spring-boot:run
```

## API

| 메서드 | 경로 | 설명 |
|---|---|---|
| POST | `/api/vouchers` | 경비 등록 → 전표 생성 (201) |
| GET | `/api/vouchers/{id}` | 전표 조회 |
| POST | `/api/vouchers/{id}/approve` | 승인 `{approver, role}` |
| POST | `/api/vouchers/{id}/reject` | 반려 `{approver, role, reason}` |
| POST | `/api/vouchers/{id}/post` | 회계 시스템에 전기. 장애면 200과 `POST_FAILED` |
| POST | `/api/receipts/draft` | 영수증 이미지로 경비 초안 |
| GET | `/api/monitoring/daily` | 일일 리포트 |

오류는 `{"code": "...", "message": "..."}` 형태이고, 코드마다 HTTP 상태가 하나입니다(`ErrorCode`).

### PowerShell 예시

```powershell
$body = @{ applicant="kim"; expenseDate="2026-12-01"; vendor="CU 편의점"; account="WELFARE"; supplyAmount=10000; vatAmount=1000; description="간식"; receiptNo="R-001" } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/vouchers -ContentType "application/json; charset=utf-8" -Body ([Text.Encoding]::UTF8.GetBytes($body))

$approve = '{"approver":"park","role":"TEAM_LEAD"}'
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/vouchers/1/approve -ContentType "application/json" -Body $approve
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/vouchers/1/post
Invoke-RestMethod -Uri http://localhost:8080/api/monitoring/daily

# 가짜 OCR: 이미지 대신 "업체|날짜|합계|부가세|신뢰도" 글자를 보냅니다
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/receipts/draft -ContentType "application/octet-stream" -Body ([Text.Encoding]::UTF8.GetBytes("CU 편의점|2026-12-01|11000|1000|0.95"))
```

전기 실패를 보려면 `application.properties`의 `ledger.fake.available=false`로 바꾸고 다시 실행하세요.

## 규칙 요약

- 전표: 차변(비용, 부가세대급금) 합계 = 대변(미지급금) 합계
- 부가세: 0이거나 공급가액의 10%(±1원)
- 상태: `SUBMITTED → APPROVED → POSTED`, `SUBMITTED → REJECTED`, `APPROVED/POST_FAILED → POSTED 또는 POST_FAILED`
- 승인 한도: 팀장 100만원 이하, 재무 책임자 제한 없음, 일반 직원 불가
- 신청자는 자기 전표를 승인할 수 없음

## 한계 (면접에서 먼저 말할 것)

- **인증이 없습니다.** 승인자와 역할을 요청 본문으로 받습니다. 실제로는 로그인(SSO)에서 가져와야 합니다.
- 금액은 원 단위 정수이고, 외화와 반올림 정책은 다루지 않습니다.
- 계정과목과 한도는 예시 값입니다.
- 한 건씩 N+1 조회가 있어 대량 조회에는 맞지 않습니다.
- 전기는 한 번 호출이며 멱등성 키와 재전송 정책은 없습니다.

문서: [설계 결정(ADR)](docs/adr) / [운영 가이드](docs/operations.md)
