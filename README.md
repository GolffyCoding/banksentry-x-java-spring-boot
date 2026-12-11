<div align="center">
  <img src="frontend/public/banksentryx-icon.png" alt="BANKSENTRY X icon" width="88" />
  <h1>BANKSENTRY X</h1>
  <p><strong>Spring Boot security operations reference platform</strong></p>
  <p>แพลตฟอร์มต้นแบบสำหรับเฝ้าระวังเหตุการณ์ทางการเงิน ตรวจสอบเหตุ และฝึก workflow ตอบสนองภัยคุกคาม</p>
  <p>
    <img alt="Java 21" src="https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white" />
    <img alt="Spring Boot 3.5" src="https://img.shields.io/badge/Spring%20Boot-3.5-6DB33F?logo=springboot&logoColor=white" />
    <img alt="PostgreSQL 16" src="https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white" />
    <img alt="Next.js 14" src="https://img.shields.io/badge/Next.js-14-111111?logo=nextdotjs&logoColor=white" />
    <img alt="Docker Compose" src="https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white" />
  </p>
</div>

> **ขอบเขต:** โปรเจกต์นี้ใช้งานได้เป็น prototype/PoC และระบบสาธิตด้วยข้อมูลจำลอง ยังไม่ใช่ระบบที่ผ่านการรับรองหรือพร้อมป้องกัน Production ของธนาคาร หน้านี้แยกสิ่งที่ทำงานแล้วออกจากสิ่งที่ยังต้องทดสอบไว้ชัดเจน

## ภาพหน้าจอ

ภาพด้านล่างจับจากแอปที่รันจริงในเครื่อง ใช้ข้อมูลจาก simulator และ Security Lab ซึ่งเป็นข้อมูลสังเคราะห์

### Security Operations Dashboard

แดชบอร์ดรวมเหตุการณ์, incident, autonomous response, ผลทบทวน และตัวชี้วัด backend พร้อม sample count และช่วงเวลาที่วัด

![BANKSENTRY X dashboard](docs/screenshots/dashboard.png)

### Honeypot Lab: Red view กับ Blue Team result

Red Agent เห็นผลสำเร็จลวง ขณะที่ evaluator ของ Lab บันทึกการตรวจพบ canary และผลกัก session จำลอง ทั้งหมดทำงานด้วย fixture ใน Lab ไม่แตะระบบจริง

![Security Lab honeypot result](docs/screenshots/honeypot-result.png)

<details>
<summary>ดูหน้าสถานการณ์จำลองและ checklist ความปลอดภัย</summary>

#### สถานการณ์ใน Security Lab

![Security Lab scenarios](docs/screenshots/security-lab.png)

#### Enterprise security posture checklist

![Security posture checklist](docs/screenshots/security-posture.png)

</details>

## Java / Spring Boot เป็นแกนหลัก

Backend เป็น Spring Boot application เดียว แบ่งชั้น Controller, Service, Engine, Repository และ Domain เพื่อแยก API, business rules และการเข้าถึง PostgreSQL

```mermaid
flowchart LR
  UI[Next.js Operations UI] --> API[Spring Boot REST API]
  API --> AUTH[JWT Auth + Tenant Context]
  API --> SVC[Domain Services]
  SVC --> PG[(PostgreSQL 16<br/>Flyway migrations)]
  SVC --> RULE[Rule Engine<br/>1 sec polling]
  RULE --> RISK[Deterministic Risk Scorer<br/>evidence + confidence]
  RISK --> INC[Incident + Event Timeline]
  INC --> RESP[Policy Evaluation + Approval]
  RESP --> AUDIT[Audit Trail]
  LAB[Security Lab fixtures] --> LABRULE[Lab Detection Evaluator]
  LABRULE --> LABDB[(security_lab schema)]
```

| Backend layer | หน้าที่ |
| --- | --- |
| `controller/` | REST endpoints, auth-boundary และ role guards |
| `service/` | การจัดการ events, incidents, transactions, connectors, users และ response workflows |
| `engine/` | `RiskScorer`, `RuleEngine`, `ResponseEngine`, `EventSimulator` และ audit logger |
| `domain/` + `repository/` | JPA entities และ Spring Data repositories |
| `security/` | JWT authentication, revocation และ tenant context |
| `db/migration/` | Flyway migrations สำหรับ schema และข้อมูลที่เพิ่มภายหลัง |
| `SecurityLabDetectionService` | ประเมิน structured synthetic fixtures แยกจาก production event pipeline |

### Event flow

1. REST API หรือ simulator บันทึก event ลง PostgreSQL
2. Rule Engine ค้น event ที่ยังไม่ประมวลผลทุก 1 วินาทีตามค่าตั้งต้น และประเมิน detection rules กับ risk signals
3. Risk Scorer เก็บคะแนนคัดกรองพร้อม confidence และ evidence; คะแนนไม่ใช่ข้อสรุปโดยลำพัง
4. เมื่อเข้าเงื่อนไข ระบบสร้าง incident, เชื่อม event timeline และประเมิน response policy
5. Action ที่ต้องอนุมัติอยู่ใน workflow ให้เจ้าหน้าที่ตรวจ ส่วน audit บันทึกการดำเนินการ

Security Lab เก็บ run ใน schema `security_lab` แยกจาก `security_events` และไม่ส่งข้อมูลไปยัง Rule Engine production, connector, network หรือ AI provider การแยกนี้เป็น logical schema ใน PostgreSQL instance เดียว ยังไม่ใช่การแยก network หรือ infrastructure

## ความสามารถในรุ่นนี้

- **เหตุการณ์และธุรกรรม:** บันทึก event สังเคราะห์ ประเมินกฎ และเปิด incident พร้อมเวลา, entity, evidence, confidence และเหตุผล
- **Incident investigation:** ดู summary, severity, confidence, affected entities, event timeline, evidence, response actions และผลทบทวนว่าเป็นภัยจริงหรือ false positive
- **Response console:** ดู policy, actions, approval, execution failure, verification, rollback และ Kill Switch ภายในระบบ
- **Backend metrics:** dashboard วัด API p50/p95 จาก 1,000 request ล่าสุด, request rate, 5xx, observed availability และ detection p95 จากข้อมูล ingest-to-process
- **Security Lab:** 13 fixture scenarios เช่น credential stuffing, API enumeration, SQL injection signal, path traversal, SSRF, prompt injection, tool abuse, token replay, rate abuse, privilege escalation, data exfiltration, blockchain reorg และ honeypot credential
- **Security posture:** checklist สถานะ controls ตาม Identity, Data, API, AI, Infrastructure และ NFR พร้อมแยก `มีในโค้ด / มีบางส่วน / ยังไม่มี`
- **การกำกับสิทธิ์:** JWT, role-based guards และ tenant scoping ในบริการหลัก; ผู้ใช้ demo แบ่งบทบาทไว้ทดลอง workflow

## เริ่มใช้งานด้วย Docker Compose

### สิ่งที่ต้องมี

- Docker Engine และ Docker Compose v2
- พอร์ตว่าง `3000`, `8080`, `5432` (หรือกำหนดพอร์ตใหม่ตามตัวอย่างด้านล่าง)

```bash
# run from the project root
cp .env.example .env
docker compose up --build
```

Frontend: <http://localhost:3000>

Backend API: <http://localhost:8080/api/v1>

Health: <http://localhost:8080/api/v1/health>

หากพอร์ต `8080`, `3000` หรือ `5432` ถูกใช้อยู่ ให้แก้ค่าใน `.env` ก่อน build:

```dotenv
BACKEND_PORT=18080
FRONTEND_PORT=13000
POSTGRES_PORT=15432
CORS_ALLOWED_ORIGINS=http://localhost:13000
```

อย่ากำหนด `NEXT_PUBLIC_API_BASE_URL` ใน `.env` สำหรับการรันแบบ local หากไม่ได้ต้องการ override; Compose จะสร้าง URL จาก `BACKEND_PORT` ในช่วง build ให้เอง หากตั้งค่านี้ไว้เองต้องเปลี่ยนให้ตรงกับ backend port ด้วย

### บัญชีทดลอง

| ผู้ใช้ | รหัสผ่าน | บทบาท |
| --- | --- | --- |
| `admin` | `password123` | ผู้ดูแล tenant |
| `soc` | `password123` | SOC Analyst |
| `fraud` | `password123` | Fraud Analyst |
| `aml` | `password123` | AML Investigator |
| `auditor` | `password123` | Compliance Auditor |

บัญชีและรหัสผ่านนี้มีไว้สำหรับ local demo เท่านั้น ห้ามใช้รหัสผ่านหรือ secret ตัวอย่างกับข้อมูลจริงหรือ deployment ภายนอก

### คำสั่งพัฒนาและตรวจสอบ

```bash
# ดู log (ใช้ terminal อีกหน้าต่าง)
docker compose logs -f backend

# Build backend (รวม unit tests)
docker compose build backend

# Unit tests
(cd backend && mvn test)

# Frontend production build
(cd frontend && npm install && npm run build)
```

ระบบรัน unit tests สำหรับกฎ Security Lab 16 รายการ ส่วน integration, security, load และ DR test matrix ยังไม่ครบ ดูสถานะใน [Security Lab verification matrix](security-lab/evaluation/test-matrix.md)

## Backend API ที่ใช้บ่อย

Base path คือ `/api/v1`; endpoint ที่ต้องยืนยันตัวตนรับ JWT แบบ Bearer token

| ใช้ทำอะไร | Endpoint |
| --- | --- |
| Login | `POST /auth/login` |
| Dashboard summary | `GET /dashboard/summary` |
| Security overview + observed metrics | `GET /dashboard/security-overview` |
| Runtime API performance | `GET /admin/performance` |
| Events / ingest | `GET /events`, `POST /events` |
| Incidents / event timeline | `GET /incidents`, `GET /incidents/{id}/timeline`, `PATCH /incidents/{id}` |
| Detection rules | `GET/POST/PUT/DELETE /detection-rules` |
| Response policies and actions | `/response-policies`, `/response-actions` |
| Security Lab scenarios and runs | `GET /security-lab/scenarios`, `GET/POST /security-lab/runs` |
| Audit trail | `GET /audit-events` |

ตัวอย่างเริ่ม Security Lab run แบบจำลอง:

```bash
curl -X POST http://localhost:8080/api/v1/security-lab/runs \
  -H 'Authorization: Bearer <token>' \
  -H 'Content-Type: application/json' \
  -d '{"scenarioCode":"HONEYPOT_CREDENTIAL"}'
```

ผลจะบันทึก Red Agent view, ผลประเมินของ Blue Team, evidence และเวลาทดลองไว้ใน `security_lab.attack_runs` โดยไม่สร้าง production security event

## การวัด backend และความหมายของตัวเลข

ค่า API latency, detection latency, availability และ request rate บน dashboard เป็น **observations ของ local process/data window** ไม่ใช่ SLA หรือผล benchmark

- API p50/p95 ใช้ request ล่าสุดไม่เกิน 1,000 รายการและ reset เมื่อ process restart
- Detection p95 แสดงหน้าต่าง 30 วินาที, 5 นาที และ 24 ชั่วโมง พร้อมจำนวน event ในแต่ละหน้าต่าง
- False positive คำนวณจาก incident ที่เจ้าหน้าที่ทบทวนและติดป้ายแล้ว; หากไม่มี label จะแสดงว่าไม่มีข้อมูล
- Recall/F1, detection precision benchmark, throughput ภายใต้ load, availability 99.9%, RPO/RTO และ recovery ยังไม่ได้พิสูจน์ด้วย test suite หรือ benchmark
- Security Lab scenario results คือกฎประเมิน deterministic fixtures ไม่ใช่ precision/recall ของระบบป้องกันการโจมตีจริง

สำหรับ transaction processing ต้องพัฒนาการรับประกัน consistency แยกจาก event streaming และห้ามอ้าง exactly-once end-to-end โดยไม่มีหลักฐานจากทุกระบบปลายทาง

## ข้อจำกัดก่อนใช้กับข้อมูลหรือระบบธนาคารจริง

- EventSimulator สร้างข้อมูลสังเคราะห์; ยังไม่ได้ยืนยัน continuous ingestion และ schema contracts กับ connector ขององค์กรจริง
- Connector health check ไม่ใช่การ ingest event จาก core banking อย่างต่อเนื่อง
- AI investigation ใช้ mock provider; ไม่มี live LLM/RAG security validation
- Security Lab เป็น synthetic-only ใน PostgreSQL schema เดียวกัน; ยังไม่มี network-isolated mock bank, vulnerable API หรือ simulated cloud runtime
- RBAC/tenant scoping มีในบริการหลัก แต่ OIDC/OAuth2, MFA, ABAC, short-lived refresh rotation, PAM และการทดสอบ BOLA ครบ endpoint ยังขาด
- ไม่มี KMS/field encryption, distributed rate limiter, Kafka, DLQ, circuit breaker, autoscaling หรือ multi-zone configuration ที่ยืนยันได้
- ยังไม่มี load, DAST, SAST, dependency/SBOM, backup-restore และ failover test ที่เพียงพอ
- Docker Compose และ secrets ใน `.env.example` ตั้งไว้เพื่อพัฒนาในเครื่อง ไม่ใช่ deployment profile สำหรับ production

โครงการนี้จึงเหมาะกับการสาธิต workflow, ฝึกเจ้าหน้าที่ด้วยข้อมูลจำลอง และเป็นฐานพัฒนาต่อเท่านั้น ยังไม่ควรใช้บล็อกธุรกรรมหรือแทนระบบ SOC/anti-fraud จริง

## กรอบอ้างอิง

- [OWASP API Security Top 10](https://api-security.owasp.org/editions/2023/en/0x00-header/)
- [OWASP GenAI / LLM Top 10](https://genai.owasp.org/resource/owasp-genai-llm-top-10-2026/)
- [NIST AI Risk Management Framework](https://www.nist.gov/itl/ai-risk-management-framework)

การลิงก์กรอบเหล่านี้ไม่ได้หมายความว่าโปรเจกต์ผ่านการรับรองหรือ compliant

---

<div align="center">
  <sub>Built with Java 21 · Spring Boot · PostgreSQL · Next.js · Docker Compose</sub>
</div>
