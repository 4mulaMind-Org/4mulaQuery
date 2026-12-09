<!-- @format -->

# 4mulaQuery — Intelligent Database Engine

<div align="center">

![4mulaQuery Preview](assets/preview.png)

**A high-performance database engine built from scratch**  
_C++ Storage Core • Java Spring Boot API • Docker Deployed_

[![Live Demo](https://img.shields.io/badge/Live%20Demo-fourmulaquery.onrender.com-gold?style=for-the-badge)](https://fourmulaquery.onrender.com)
[![Java](https://img.shields.io/badge/Java-25-orange?style=for-the-badge&logo=java)](https://www.java.com)
[![C++](https://img.shields.io/badge/C++-17-blue?style=for-the-badge&logo=cplusplus)](https://isocpp.org)
[![Docker](https://img.shields.io/badge/Docker-Deployed-2496ED?style=for-the-badge&logo=docker)](https://docker.com)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5.16-6DB33F?style=for-the-badge&logo=springboot)](https://spring.io)

</div>

---

## What is 4mulaQuery?

4mulaQuery is a custom-built relational database engine written from scratch in **C++**, exposed via a **Java Spring Boot REST API**, and deployed using **Docker**. It implements core database concepts including binary file storage, page management, and CRUD operations — without using any existing database library.

> Built to understand how databases actually work under the hood.

---

## Architecture 

```
┌─────────────────────────────────────────────────────────┐
│                    Browser / Client                     │
│              fourmulaquery.onrender.com                 │
└──────────────────────┬──────────────────────────────────┘
                       │ HTTP
┌──────────────────────▼──────────────────────────────────┐
│              Java Spring Boot API Layer                 │
│                                                         │
│  ApiController.java   →  REST Endpoints                 │
│  EngineService.java   →  Orchestrator                   │
│  ProcessManager.java  →  C++ Process Lifecycle          │
│  StreamHandler.java   →  stdin / stdout I/O             │
│  QueryLogger.java     →  ML Data Collection             │
│  CommandType.java     →  Command Enum                   │
│  QueryLog.java        →  Query Data Model               │
└──────────────────────┬──────────────────────────────────┘
                       │ subprocess (stdin/stdout)
┌──────────────────────▼──────────────────────────────────┐
│              C++ Database Engine (Core)                 │
│                                                         │
│  main.cpp     →  Command Dispatcher                     │
│  pager.h      →  Binary File I/O (Read/Write)           │
│  common.h     →  Row Schema & Constants                 │
└──────────────────────┬──────────────────────────────────┘
                       │ binary read/write
┌──────────────────────▼──────────────────────────────────┐
│              4mulaQuery.db  (Binary File)               │
└─────────────────────────────────────────────────────────┘
```

---

## Project Structure

```
4mulaQuery/
│
├── app/                          # Java Spring Boot Application
│   ├── src/main/java/com/formulaquery/api/
│   │   ├── ApiApplication.java       # Entry point
│   │   ├── ApiController.java        # REST API endpoints
│   │   ├── WebController.java        # Serves frontend
│   │   ├── EngineService.java        # Main orchestrator
│   │   ├── ProcessManager.java       # C++ process manager
│   │   ├── StreamHandler.java        # I/O stream handler
│   │   ├── QueryLogger.java          # ML data collector
│   │   ├── QueryLog.java             # Query data model
│   │   └── CommandType.java          # Command type enum
│   ├── src/main/resources/static/
│   │   ├── index.html                # Interface of the application
|   |   ├── style.css                 # Layout styles
|   |   ├── app.js                    # Core frontend logic controller
│   │   └── Logo.jpg                  # App logo
│   └── pom.xml
│
├── core/                         # C++ Database Engine
│   ├── main.cpp                      # Engine entry point
│   ├── pager.h                       # Disk I/O handler
│   └── common.h                      # Data structures
│
├── assets/                       # Repository assets
│   └── preview.png                   # Site preview screenshot
│
├── data/                         # Persistent Data (Docker volume)
│   ├── 4mulaQuery.db                 # Binary database file
│   └── query_logs.csv                # ML training data logs
│
├── Dockerfile                    # Multi-stage build
└── docker-compose.yml            # Container orchestration
```

---

## Tech Stack

| Layer            | Technology                                        |           Purpose                          |
| ---------------- | --------------------------------------------------| ------------------------------------------ |
| Storage Engine   | C++ 17                                            | Binary file I/O, CRUD operations           |
| API Layer        | Java 25 + Spring Boot 3.5                         | REST endpoints, process bridge             |
| Build Tool       | Maven                                             | Java dependency management                 |
| NLP Integration  | 4mulaMind-LLM + local Ollama                      | Self-hosted intent translation and data chat |
| Frontend         | HTML + CSS + JavaScript                           | Database UI                                |
| Containerization | Docker + Docker Compose                           | Deployment                                 |
| Hosting          | Render.com                                        | Live cloud deployment                      |
| ML Analytics     | Python + Pandas + Matplotlib + Scikit-learn       | Query anomaly detection + pattern analysis |
| ML Model         | Isolation Forest                                  | Slow query detection, risk scoring         |
| Auth Database    | MongoDB Atlas                                     | Permanent user storage, OTP |
| Email            | JavaMail + Gmail | OTP for password reset         |
| ML Model         | Scikit-learn Isolation Forest | Anomaly detection |
---

## API Endpoints

Base URL: `https://fourmulaquery.onrender.com`

| Method | Endpoint               | Description          | Example                                          |
| ------ | ---------------------- | -------------------- | ------------------------------------------------ |
| GET    | `/api/insert`          | Insert a new record  | `/api/insert?id=1&name=John&email=john@test.com` |
| GET    | `/api/all`             | Fetch all records    | `/api/all`                                       |
| GET    | `/api/search`          | Search by ID         | `/api/search?id=1`                               |
| GET    | `/api/delete`          | Delete by ID         | `/api/delete?id=1`                               |
| POST   | `/api/auth/forgot`     | Send OTP             |
| POST   | `/api/auth/reset`      | Reset password       |
| POST   | `/api/import/flexible` | Any CSV → MongoDB    |
| GET    | `/api/datasets`        | List datasets        |
| GET    | `/api/dataset/{name}`  | Get dataset records  |
| GET    | `/api/agent/all`      | Authenticated read-only agent access |
| GET    | `/api/agent/search?id=42` | Authenticated read-only agent search |

The `/api/agent` endpoints require `Authorization: Bearer <token>` with a token of at least
32 characters. Configure `FOURMULAQUERY_AGENT_API_TOKEN` in the server environment and use the same
secret as `FOURMULAQUERY_API_TOKEN` in Browser4mula. The Browser4mula integration can only read
records; its natural-language database intents are translated by 4mulaMind-LLM.

### Example Response

```
1,John,john@test.com
2,Jane,jane@test.com
```

---

## Row Schema

Each record stored in binary format:

```
┌──────────┬──────────────────┬───────────────────────────────────────┐
│  id      │  username        │  email                                │
│  4 bytes │  32 bytes        │  255 bytes                            │
│ uint32_t │  char[32]        │  char[255]                            │
└──────────┴──────────────────┴───────────────────────────────────────┘
Total: 291 bytes per row
```

---

## Setup & Installation

### Prerequisites

- Docker & Docker Compose installed
- Git

### Run Locally

For the Browser4mula/4mulaMind integration, configure these environment variables before starting
the container. Keep all tokens in a local environment file or deployment secret manager; do not
commit them:

```text
NLP_SERVER_URL=http://host.docker.internal:5001
NLP_SERVER_API_TOKEN=<same strong token configured on 4mulaMind-LLM>
FOURMULAQUERY_AGENT_API_TOKEN=<random token with at least 32 characters>
```

External database credentials are encrypted with `DB_CONN_ENCRYPTION_KEY`. The app can start
without it, but external connection creation and query endpoints return `503` until it is set.
Configure a strong random secret in the deployment environment, keep it stable across deploys,
and never commit it; changing it makes previously encrypted connection passwords unreadable.

Because requests originate inside Docker, the LLM gateway must listen on the host interface with
API authentication enabled; restrict that port to the local machine/container network and do not
expose it directly to the public internet.

```bash
# 1. Clone the repository
git clone https://github.com/4mulaMind/4mulaQuery.git
cd 4mulaQuery

# 2. Create data directory
mkdir -p data

# 3. Build and run with Docker
docker-compose up --build

# 4. Open in browser
open http://localhost:8080
```

### Build Without Docker

```bash
# C++ Engine
g++ -O3 -std=c++17 core/main.cpp -o core/4mulaQuery

# Java API
cd app
mvn clean package -DskipTests
java -jar target/4mulaQuery-API.jar
```

---

## OOP Design (Java Layer)

The Java layer follows **Single Responsibility Principle** — each class does exactly one thing:

```
EngineService      → Orchestrates all components
ProcessManager     → Spawns and kills C++ process
StreamHandler      → Writes to stdin, reads from stdout
QueryLog           → Data model for one query execution
QueryLogger        → Saves query logs to CSV for ML
CommandType        → Enum: INSERT | SEARCH | DELETE | ALL
```

---

### Login

![Login](assets/login.png)

### Dashboard

![Dashboard](assets/dashboard.png)

### Analytics

![Analytics](assets/analytics-dashboard.png)

## Analytics Results

| Query Distribution                       | Execution Time                        |
| ---------------------------------------- | ------------------------------------- |
| ![](assets/analytics/1_distribution.png) | ![](assets/analytics/2_exec_time.png) |

| Success Rate                        | Timeline                             |
| ----------------------------------- | ------------------------------------ |
| ![](assets/analytics/3_success.png) | ![](assets/analytics/4_timeline.png) |
| 
## ML Anomaly Detection Results

| Anomaly Timeline | Risk Scores |
|---|---|
| ![](assets/ml_analytics/1_anomaly_timeline.png) | ![](assets/ml_analytics/2_risk_scores.png) |

| Health Score | Type Performance |
|---|---|
| ![](assets/ml_analytics/3_health_gauge.png) | ![](assets/ml_analytics/4_type_performance.png) |
---

## ML Query Optimizer (Upcoming)

Every query is automatically logged to `data/query_logs.csv`:

```csv
timestamp,type,execution_ms,success,command
2026-03-29 12:00:01,INSERT,245,true,"insert,1,John,john@test.com"
2026-03-29 12:00:05,SEARCH,183,true,"search,1"
2026-03-29 12:00:09,DELETE,312,true,"delete,1"
```

### Planned ML Pipeline

```
query_logs.csv
      │
      ▼
Python Data Analysis    → EDA, patterns, slow query detection
      │
      ▼
ML Model Training       → Random Forest / Decision Tree
      │
      ▼
Query Optimizer         → Predict best execution strategy
      │
      ▼
REST API Integration    → Java calls Python optimizer
      │
      ▼
Dashboard Analytics     → Real-time performance graphs
```

---

## Roadmap

- [x] C++ binary storage engine
- [x] Java Spring Boot REST API
- [x] Docker deployment
- [x] Web UI with auth system
- [x] Query logging for ML
- [x] OOP refactor (Single Responsibility)
- [x] Python query analytics (analyze.py)
- [x] Analytics Dashboard (Live charts + real-time stats)
- [x] Backend persistent user authentication
- [x] B+ Tree indexing — O(log n) operations
- [x] Python ML Anomaly Detection (Isolation Forest)
- [x] ML Risk Scoring per query
- [x] Engine Health Score
- [x] MongoDB auth — permanent storage
- [x] Email OTP — forgot password system  
- [x] ML Anomaly Detection (Isolation Forest)
- [x] Flexible CSV Import → MongoDB
- [x] Dataset Viewer
- [ ] SQL Parser (Lexer + AST)
- [ ] ML Query Optimizer (predict slow queries)
- [ ] Distributed version
- [ ] NLP Query Interface
- [ ] Screenshot → CSV (Vision AI)
- [ ] Chat with your Data
- [ ] Multi-DB Support (PostgreSQL, Cassandra)

---

## Key Concepts Implemented

| Concept                         | Where                 |
| ------------------------------- | --------------------- |
| Binary File I/O                 | `pager.h`             |
| Process Spawning (IPC)          | `ProcessManager.java` |
| Stream Redirection              | `StreamHandler.java`  |
| Fixed-width Record Storage      | `common.h`            |
| REST API Design                 | `ApiController.java`  |
| Multi-stage Docker Build        | `Dockerfile`          |
| Single Responsibility Principle | All Java classes      |
| Data Collection for ML          | `QueryLogger.java`    |

---

<div align="center">

**4mulaQuery** — Built from scratch to understand databases from the ground up.

</div>
