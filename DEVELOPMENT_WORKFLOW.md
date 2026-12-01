# LeadFlow — Development Workflow

## 1. Repository & Branching Model
- Remote GitHub Repo: `https://github.com/ManojDalavoyD/LEADFLOW-APPLICATION.git`
- Local Workspace: `D:\LEADFLOW`
- Jira Project: `KAN` (`LEADFLOW-APPLICATION-DEV` on `dalavoymanoj.atlassian.net`)

### Branch Rules
- `main`: stable production branch (never commit directly).
- `develop`: integration branch (PRs target `develop`).
- `feature/LF-XXX-short-description` or `docs/LF-XXX-short-description`: per-ticket feature branch created from `develop`.
- `bugfix/LF-XXX-short-description`: per-ticket bugfix branch created from `develop`.

## 2. Ticket Execution Protocol
For every Jira ticket (`KAN-X` / `LF-XXX`):
1. Confirm prerequisite/dependent tickets are merged into `develop`.
2. Move Jira ticket to **In Progress**.
3. Pull latest `develop` and create a fresh branch from `develop`.
4. Implement **only** the scope of that ticket (do not modify unrelated working modules).
5. Add/update unit and integration tests for the ticket.
6. Run relevant tests and verify backend + frontend builds.
7. Review `git status` and `git diff`.
8. Commit referencing the Jira ID (e.g., `feat(LF-101): initialize Spring Boot backend`), push branch, and open a PR into `develop`.
9. Move Jira ticket to **In Review**, await human review, and **never** merge automatically without approval.

## 3. Epic & Jira Reference Map
- **EPIC 1 (`KAN-4`):** Project Foundation (`LF-100` `KAN-5`, `LF-101`..`LF-105` `KAN-15`..`KAN-19`)
- **EPIC 2 (`KAN-6`):** Auth & RBAC (`LF-201`..`LF-205` `KAN-20`..`KAN-24`)
- **EPIC 3 (`KAN-7`):** Campaigns & Approval (`LF-301`..`LF-304` `KAN-25`..`KAN-28`)
- **EPIC 4 (`KAN-8`):** Contacts & CSV Import (`LF-401`..`LF-406` `KAN-29`..`KAN-34`)
- **EPIC 5 (`KAN-9`):** Email & Public Responses (`LF-501`..`LF-509` `KAN-35`..`KAN-43`)
- **EPIC 6 (`KAN-10`):** Leads & Sales (`LF-601`..`LF-605` `KAN-44`..`KAN-48`)
- **EPIC 7 (`KAN-11`):** Pricing, Quotes & Underwriting (`LF-701`..`LF-705` `KAN-49`..`KAN-53`)
- **EPIC 8 (`KAN-12`):** Dashboards & Audit (`LF-801`..`LF-806` `KAN-54`..`KAN-59`)
- **EPIC 9 (`KAN-13`):** Testing & Quality Gates (`LF-901`..`LF-905` `KAN-60`..`KAN-64`)
- **EPIC 10 (`KAN-14`):** Docker & AWS Deployment (`LF-1001`..`LF-1012` `KAN-65`..`KAN-76`)
