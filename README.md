# Webhook Ingestion

Minimal Java 21 / Spring Boot / Maven baseline for the webhook ingestion system.

## Prerequisites

- JDK 21
- Maven 3.9+
- MySQL Community Server 8.4 or later installed directly on Windows

## Configure MySQL on Windows

Start the MySQL80 Windows service from Services, or run this in an elevated PowerShell window:

```text
Start-Service MySQL80
```

Using the MySQL command-line client, create the application database and user:

```sql
CREATE DATABASE webhook_ingestion;
CREATE USER 'webhook_app'@'localhost' IDENTIFIED BY 'choose-a-local-password';
GRANT ALL PRIVILEGES ON webhook_ingestion.* TO 'webhook_app'@'localhost';
FLUSH PRIVILEGES;
```

The default application settings expect MySQL on `localhost:3306`. Set the connection values in PowerShell before starting the application:

```text
$env:DB_URL = 'jdbc:mysql://localhost:3306/webhook_ingestion?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'
$env:DB_USERNAME = 'webhook_app'
$env:DB_PASSWORD = 'choose-a-local-password'
```

## Run the application

```text
mvn spring-boot:run
```

The datasource can be overridden with `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`.

## Verify the database connection

Open `http://localhost:8080/actuator/health`.

With MySQL available, the response should report an `UP` application and database health status.

## Stop MySQL

Stop the `MySQL80` service from Windows Services, or run:

```text
Stop-Service MySQL80
```
