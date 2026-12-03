# LeadFlow — Deployment Architecture

## 1. Local Development Environment (Docker Compose)
Single `docker-compose.yml` running:
- `mysql` (MySQL 8.0, port `3306`, persistent volume, healthcheck)
- `mailpit` (Web UI `8025`, SMTP `1025`)
- `backend` (Spring Boot `local` profile, port `8080`)
- `frontend` (React JS Vite dev server, port `5173`)

Secrets are never committed; `.env.example` documents required variables.

## 2. AWS Production Architecture
- **Frontend:** Vite React JS production build → Private Amazon S3 bucket (OAC) → **CloudFront** (HTTPS, SPA routing fallback).
- **Backend:** Internet → **Application Load Balancer** (HTTPS) → **ECS Fargate** running Spring Boot (`prod` profile).
- **Database:** **Amazon RDS MySQL 8** in private subnets (reachable only from ECS backend security group; automated backups enabled).
- **Storage:** Private **Amazon S3** bucket for uploaded contact CSV files (`StorageService` → `S3StorageService`). Import validation reports are persisted in RDS and report CSVs are generated on demand.
- **Email:** **Amazon SES** verified identity with SPF/DKIM (`EmailService` → `SesEmailService`).
- **Secrets & Monitoring:** **AWS Secrets Manager** injected via ECS task execution/task roles; **CloudWatch** log groups for backend/ECS logs.
- **CI/CD & Registry:** GitHub Actions → Build & test → Push backend image to **Amazon ECR** → Deploy ECS Fargate + sync frontend build to S3/CloudFront.

## 3. Public Demo Deployment (AWS Free Plan)

For a low-component demo, use `docker-compose.demo.yml` on one small EC2 instance, a single-AZ RDS MySQL database, SES SMTP, and a CloudFront distribution in front of the EC2 Nginx container. This avoids an Application Load Balancer and NAT Gateway. Check the AWS Free plan limits and remaining credits for the account and Region before creating resources; Free plan availability is not an assurance that every configuration or usage amount is free.

The browser uses the CloudFront HTTPS URL for both the React app and `/api/*`. Nginx serves the Vite production bundle and proxies `/api/*` to Spring Boot on the private Compose network. Campaign email response links use `FRONTEND_URL`, so it must be the CloudFront URL without a trailing slash. RDS stays in private subnets and accepts MySQL only from the EC2 security group. The EC2 security group should allow port 80 only from the CloudFront origin-facing managed prefix list; use Systems Manager Session Manager for administration instead of opening SSH.

Campaigns, contacts, responses, and leads are stored in RDS. Uploaded CSV files are stored in the private S3 bucket; the demo backend no longer mounts a local upload volume.

### Demo configuration

1. In the same AWS Region, create a single-AZ MySQL RDS database and a security-group rule allowing port 3306 only from the EC2 security group.
2. In SES, verify the sender identity and the mailbox that will receive the demo campaign. New SES accounts are in the sandbox, so all campaign recipients must be verified. Generate SES SMTP credentials for the same Region; these are not IAM access keys.
3. Create a small EC2 instance with Docker Compose, a public IPv4 address, an instance role for Systems Manager and the S3 permissions below, and access to the RDS security group. Restrict inbound HTTP to CloudFront's origin-facing prefix list.
4. Create a CloudFront distribution with the EC2 public DNS name as a custom HTTP origin on port 80. Set viewer protocol policy to redirect HTTP to HTTPS, disable caching, and forward all viewer headers, cookies, and query strings. The response token in campaign links is a query parameter and must reach the app.
5. Create a private S3 bucket in `ap-southeast-2`. Keep all S3 Block Public Access settings enabled and configure default bucket encryption (SSE-S3 or SSE-KMS). Do not grant public access or use public object URLs.
6. On EC2, clone the repository, create a private `.env.demo` from `backend/production-env.example`, and set the RDS JDBC URL/user/password, CloudFront URL, random JWT/webhook secrets, verified sender, SES SMTP endpoint, SES SMTP credentials, and S3 bucket settings. Do not commit or email secret values.
7. For the first start against the empty RDS database, set `APP_BOOTSTRAP_ADMIN_ENABLED=true` and inject a unique admin name, email, and strong password. Start with `docker compose --env-file .env.demo -f docker-compose.demo.yml up --build -d --wait`. After the admin is created, set the flag to `false` and recreate the backend with `docker compose --env-file .env.demo -f docker-compose.demo.yml up -d backend`.
8. Sign in as the bootstrapped admin and create marketing manager, campaign manager, and sales agent users in the app. Create and approve a campaign, import one contact using the verified recipient mailbox, and send the campaign. Open the SES message, submit its public response form, then show the resulting lead in the sales workspace.

### S3 storage configuration

The `prod` profile selects S3 by default; local development continues to use the local filesystem. The demo Compose deployment passes these settings to the backend:

| Variable | Required | Purpose |
| --- | --- | --- |
| `APP_STORAGE_PROVIDER` | Yes for production (`s3`) | Selects S3; `local` remains the default outside `prod`. |
| `APP_STORAGE_BUCKET` | Yes | Name of the private bucket created in `ap-southeast-2`. |
| `APP_STORAGE_REGION` | Yes for production | Bucket region; set to `ap-southeast-2`. |
| `APP_STORAGE_LOCAL_DIR` | No | Local filesystem root; defaults to `./storage`. |

Attach an EC2 instance profile and do not configure static AWS access keys in `.env.demo`. The AWS SDK uses its default credential provider chain and obtains temporary role credentials from the instance profile. The application stores uploaded contact CSV objects under `campaigns/`; it does not need `s3:ListBucket`. Grant the instance role this policy after replacing the bucket placeholder:

```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Action": [
        "s3:PutObject",
        "s3:GetObject",
        "s3:DeleteObject"
      ],
      "Resource": "arn:aws:s3:::YOUR_PRIVATE_BUCKET_NAME/campaigns/*"
    }
  ]
}
```

Keep the bucket private, leave all Block Public Access controls enabled, and enable default encryption. No `s3:ListBucket` permission or public URL is used. Import validation reports are persisted in RDS and CSV downloads are generated from that report on demand; those generated responses are not separately archived in S3. New uploaded CSVs are stored in the configured bucket. Files uploaded to the old local volume before switching providers are not automatically copied to S3; retain that volume until any needed legacy files have been migrated or are no longer required.

For local development, leave `APP_STORAGE_PROVIDER` unset or set it to `local`; no AWS credentials or S3 bucket are required. The `docker-compose.demo.yml` deployment removes the local upload volume mount because production uploads use S3. To verify the configured bucket, upload a test CSV through the campaign import flow, verify it appears under `campaigns/<campaign-id>/` in the private bucket, and verify import history/report downloads still work in the application. Do not make the object public to test access.

Use the AWS Free Tier/Cost and Usage screens to watch credits and service limits. SES sandbox sending is limited to verified recipients, 200 messages per day, and one message per second. Request SES production access only if the demo must email addresses that are not verified.

## 4. AWS Security Requirements
- Use IAM roles (ECS Task Role / OIDC) instead of long-lived IAM access keys.
- Never place RDS or S3 buckets on public access.
- Restrict CORS to the deployed CloudFront/custom HTTPS frontend origin.
- Never commit production `.env` files, JWT signing keys, DB passwords, or SMTP/SES credentials.

## 5. Cost Governance Notice
Before provisioning AWS resources in EPIC 10 (`LF-1006`+), estimate monthly costs (NAT Gateway vs VPC endpoints, Fargate vCPU/RAM, RDS single-AZ vs multi-AZ, ALB, CloudFront/S3/SES). Free-tier eligibility and exact billing depend on AWS account status, region, and current AWS pricing.
