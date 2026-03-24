# CareQ Backend Configuration Files

This directory contains environment-specific Keycloak setup configuration files for deploying the CareQ SSO service.

## Files Overview

### Setup Configuration Files (Keycloak)
- `dev.setup.json` - Development environment Keycloak setup
- `sit.setup.json` - SIT (System Integration Testing) environment Keycloak setup  
- `prod.setup.json` - Production environment Keycloak setup

### Application Configuration Files
**Note:** DevOps teams must provide their own `application.properties` file for each environment. The setup.json files in this directory only configure Keycloak settings.

## Key Features

Each setup.json file includes:
- **Realm configuration** - Realm settings, security policies, session timeouts
- **Client configuration** - OAuth2 client settings, redirect URIs, web origins
- **Roles** - Realm roles (PATIENT, DOCTOR, CLINICAL_STAFF, ADMIN) and client roles
- **Service Account Roles** - Admin roles for the service account (manage-users, view-users, realm-admin)
- **Environment-specific settings** - Different security levels and token lifespans per environment

## Environment Variables Explained

### Why Are Environment Variables Required?

Environment variables are used to **keep sensitive credentials secure** and prevent them from being hardcoded in configuration files or committed to version control.

### Required Environment Variables

#### 1. `KEYCLOAK_ADMIN_USER` and `KEYCLOAK_ADMIN_PASSWORD`
**Purpose:** Admin credentials to connect to Keycloak Admin API

**Used for:**
- Creating/updating realms
- Creating/updating clients
- Creating/updating roles
- Managing users via the Admin API

**Referenced in:** `application.properties`
```properties
keycloak.admin.username=${KEYCLOAK_ADMIN_USER}
keycloak.admin.password=${KEYCLOAK_ADMIN_PASSWORD}
```

**Example:**
```bash
# Windows
set KEYCLOAK_ADMIN_USER=durairaj
set KEYCLOAK_ADMIN_PASSWORD=1592@dj

# Linux/Mac
export KEYCLOAK_ADMIN_USER=durairaj
export KEYCLOAK_ADMIN_PASSWORD=1592@dj
```

#### 2. `KEYCLOAK_CLIENT_SECRET`
**Purpose:** OAuth2 client secret for the `careq-alberta` client

**Used for:**
- Client authentication with Keycloak
- Service account authentication
- Token generation and validation

**Referenced in:** `setup.json`
```json
{
  "clientId": "careq-alberta",
  "secret": "${KEYCLOAK_CLIENT_SECRET}"
}
```

**Example:**
```bash
# Windows
set KEYCLOAK_CLIENT_SECRET=p6HlpxAm01gGnnQsXXBhdjWkhKYLEPNj

# Linux/Mac
export KEYCLOAK_CLIENT_SECRET=p6HlpxAm01gGnnQsXXBhdjWkhKYLEPNj
```

#### 3. Other Environment Variables (in application.properties)
- `DB_PASSWORD` - Database password
- `MAIL_PASSWORD` - Email server password
- Any other sensitive configuration values

### Security Best Practices

✅ **DO:**
- Use environment variables for all sensitive data
- Store secrets in a secrets manager (AWS Secrets Manager, Azure Key Vault, etc.)
- Rotate credentials regularly
- Use different secrets for each environment

❌ **DON'T:**
- Hardcode passwords in configuration files
- Commit secrets to version control
- Share production secrets via email or chat
- Use the same secrets across environments

## Phone Number Login Support

### Overview

The setup allows users to login with **both email and phone number**. This is achieved by using phone numbers as usernames.

### How It Works

**Keycloak Configuration:**
- `loginWithEmailAllowed: true` - Users can login with email
- `registrationEmailAsUsername: true` - Email is used as username by default

**For Phone Number Login:**
When creating users, use the phone number as the username:

```json
{
  "username": "+919876543210",
  "email": "user@example.com",
  "emailVerified": true,
  "enabled": true,
  "attributes": {
    "phoneNumber": ["+919876543210"],
    "phoneNumberVerified": ["true"]
  }
}
```

### User Registration Flow

When registering a new user in your application:

1. **Collect user data:**
   - Phone number: `+919876543210`
   - Email: `user@example.com`
   - Name, password, etc.

2. **Create user in Keycloak:**
   ```java
   UserRepresentation user = new UserRepresentation();
   user.setUsername(phoneNumber);  // Use phone as username
   user.setEmail(email);
   user.setEmailVerified(true);
   user.setEnabled(true);
   
   // Add phone as custom attribute
   Map<String, List<String>> attributes = new HashMap<>();
   attributes.put("phoneNumber", Arrays.asList(phoneNumber));
   attributes.put("phoneNumberVerified", Arrays.asList("true"));
   user.setAttributes(attributes);
   ```

3. **Set password:**
   ```java
   CredentialRepresentation credential = new CredentialRepresentation();
   credential.setType(CredentialRepresentation.PASSWORD);
   credential.setValue(password);
   credential.setTemporary(false);
   user.setCredentials(Arrays.asList(credential));
   ```

### Login Options

Users can now login with:

**Option 1: Phone Number**
```
Username: +919876543210
Password: ********
```

**Option 2: Email**
```
Username: user@example.com
Password: ********
```

Both will authenticate the same user!

### Important Considerations

1. **Phone Number Format:**
   - Always use international format: `+[country_code][number]`
   - Example: `+919876543210` (India), `+14155552671` (USA)
   - Ensures uniqueness across countries

2. **Validation:**
   - Validate phone number format before creating user
   - Check for duplicates (both phone and email must be unique)
   - Verify phone number via OTP before setting `phoneNumberVerified: true`

3. **Custom Attributes:**
   - Store phone number in both `username` and `attributes.phoneNumber`
   - This allows searching users by phone number
   - Add `phoneNumberVerified` attribute for verification status

### Example User Creation API

```java
@PostMapping("/auth/register")
public ResponseEntity<?> registerUser(@RequestBody UserRegistrationRequest request) {
    // Validate phone number format
    if (!isValidPhoneNumber(request.getPhoneNumber())) {
        return ResponseEntity.badRequest().body("Invalid phone number format");
    }
    
    // Check if phone number already exists
    if (userExists(request.getPhoneNumber())) {
        return ResponseEntity.badRequest().body("Phone number already registered");
    }
    
    // Create user in Keycloak with phone as username
    UserRepresentation user = new UserRepresentation();
    user.setUsername(request.getPhoneNumber());
    user.setEmail(request.getEmail());
    user.setFirstName(request.getFirstName());
    user.setLastName(request.getLastName());
    user.setEnabled(true);
    
    // Add custom attributes
    Map<String, List<String>> attributes = new HashMap<>();
    attributes.put("phoneNumber", Arrays.asList(request.getPhoneNumber()));
    attributes.put("phoneNumberVerified", Arrays.asList("false")); // Verify via OTP
    user.setAttributes(attributes);
    
    // Set password
    CredentialRepresentation credential = new CredentialRepresentation();
    credential.setType(CredentialRepresentation.PASSWORD);
    credential.setValue(request.getPassword());
    credential.setTemporary(false);
    user.setCredentials(Arrays.asList(credential));
    
    // Create user in Keycloak
    keycloakAdmin.realm("careq-realm").users().create(user);
    
    // Send OTP for phone verification
    sendPhoneVerificationOTP(request.getPhoneNumber());
    
    return ResponseEntity.ok("User registered successfully");
}
```

### Benefits

✅ **Flexibility:** Users choose their preferred login method  
✅ **No Custom Code:** Uses standard Keycloak features  
✅ **Secure:** Both email and phone are unique identifiers  
✅ **Simple:** No custom authentication flows needed



## DevOps Deployment Guide

### Deployment Folder Structure

For each environment, DevOps must create a deployment folder with the following structure:

```
deployment/
├── careq-sso-0.0.1-SNAPSHOT.jar
├── application.properties          (DevOps provides - environment-specific)
└── setup.json                      (copied from config/dev|sit|prod.setup.json)
```

**Important:** 
- `application.properties` - DevOps must create this file with database, Keycloak connection, email, and other application settings for the specific environment
- `setup.json` - Copy the appropriate file from this config directory (dev.setup.json, sit.setup.json, or prod.setup.json)

### Environment-Specific Deployment

#### Development Environment

**Linux/Mac:**
```bash
# 1. Create deployment directory
mkdir deployment-dev
cd deployment-dev

# 2. Copy JAR file
cp ../careq-sso/target/careq-sso-0.0.1-SNAPSHOT.jar .

# 3. Copy dev setup configuration
cp ../config/dev.setup.json ./setup.json

# 4. Create application.properties file (DevOps provides this)
# Example content - customize for your environment:
cat > application.properties << 'EOF'
server.port=8081
spring.application.name=careQ
spring.datasource.url=jdbc:postgresql://localhost:5432/careq
spring.datasource.username=postgres
spring.datasource.password=${DB_PASSWORD}
keycloak.realm=careq
keycloak.auth-server-url=http://localhost:8080
keycloak.client-id=careq-alberta
keycloak.client-secret=${KEYCLOAK_CLIENT_SECRET}
keycloak.admin.username=${KEYCLOAK_ADMIN_USER}
keycloak.admin.password=${KEYCLOAK_ADMIN_PASSWORD}
# ... add other required properties
EOF

# 5. Set environment variables
export KEYCLOAK_ADMIN_USER=durairaj
export KEYCLOAK_ADMIN_PASSWORD=your-password
export KEYCLOAK_CLIENT_SECRET=your-client-secret
export DB_PASSWORD=postgres

# 6. Run with setup enabled (first time or when Keycloak config changes)
java -jar careq-sso-0.0.1-SNAPSHOT.jar \
  --spring.config.location=file:./application.properties \
  --keycloak.setup.enabled=true \
  --keycloak.setup.config=./setup.json

# 7. Run normally (subsequent starts)
java -jar careq-sso-0.0.1-SNAPSHOT.jar \
  --spring.config.location=file:./application.properties
```

**Windows (PowerShell):**
```powershell
# 1. Create deployment directory
mkdir deployment-dev
cd deployment-dev

# 2. Copy JAR file
copy ..\careq-sso\target\careq-sso-0.0.1-SNAPSHOT.jar .

# 3. Copy dev setup configuration
copy ..\config\dev.setup.json .\setup.json

# 4. Create application.properties file (DevOps provides this)
# Manually create this file with the content shown above

# 5. Set environment variables
$env:KEYCLOAK_ADMIN_USER="durairaj"
$env:KEYCLOAK_ADMIN_PASSWORD="your-password"
$env:KEYCLOAK_CLIENT_SECRET="your-client-secret"
$env:DB_PASSWORD="postgres"

# 6. Run with setup enabled (first time or when Keycloak config changes)
java -jar careq-sso-0.0.1-SNAPSHOT.jar `
  --spring.config.location=file:./application.properties `
  --keycloak.setup.enabled=true `
  --keycloak.setup.config=./setup.json

# 7. Run normally (subsequent starts)
java -jar careq-sso-0.0.1-SNAPSHOT.jar `
  --spring.config.location=file:./application.properties
```

**Windows (CMD):**
```cmd
REM 1. Create deployment directory
mkdir deployment-dev
cd deployment-dev

REM 2. Copy JAR file
copy ..\careq-sso\target\careq-sso-0.0.1-SNAPSHOT.jar .

REM 3. Copy dev setup configuration
copy ..\config\dev.setup.json .\setup.json

REM 4. Create application.properties file (DevOps provides this)
REM Manually create this file with the content shown above

REM 5. Set environment variables
set KEYCLOAK_ADMIN_USER=durairaj
set KEYCLOAK_ADMIN_PASSWORD=your-password
set KEYCLOAK_CLIENT_SECRET=your-client-secret
set DB_PASSWORD=postgres

REM 6. Run with setup enabled (first time or when Keycloak config changes)
java -jar careq-sso-0.0.1-SNAPSHOT.jar --spring.config.location=file:./application.properties --keycloak.setup.enabled=true --keycloak.setup.config=./setup.json

REM 7. Run normally (subsequent starts)
java -jar careq-sso-0.0.1-SNAPSHOT.jar --spring.config.location=file:./application.properties
```

#### SIT Environment

**Linux/Mac:**
```bash
# 1. Create deployment directory
mkdir deployment-sit
cd deployment-sit

# 2. Copy JAR file
cp ../careq-sso/target/careq-sso-0.0.1-SNAPSHOT.jar .

# 3. Copy SIT setup configuration
cp ../config/sit.setup.json ./setup.json

# 4. Create application.properties file (DevOps provides this)
# Must include: database URL, Keycloak URL, email config, etc.
# See dev example above for reference

# 5. Set environment variables (from secrets manager)
export KEYCLOAK_ADMIN_USER=${SIT_KEYCLOAK_ADMIN}
export KEYCLOAK_ADMIN_PASSWORD=${SIT_KEYCLOAK_PASSWORD}
export KEYCLOAK_CLIENT_SECRET=${SIT_CLIENT_SECRET}
export DB_PASSWORD=${SIT_DB_PASSWORD}
# ... other environment variables

# 6. Run with setup enabled (first time or when Keycloak config changes)
java -jar careq-sso-0.0.1-SNAPSHOT.jar \
  --spring.config.location=file:./application.properties \
  --keycloak.setup.enabled=true \
  --keycloak.setup.config=./setup.json

# 7. Run normally (subsequent starts)
java -jar careq-sso-0.0.1-SNAPSHOT.jar \
  --spring.config.location=file:./application.properties
```

**Windows (PowerShell):**
```powershell
# 1. Create deployment directory
mkdir deployment-sit
cd deployment-sit

# 2. Copy JAR file
copy ..\careq-sso\target\careq-sso-0.0.1-SNAPSHOT.jar .

# 3. Copy SIT setup configuration
copy ..\config\sit.setup.json .\setup.json

# 4. Create application.properties file (DevOps provides this)
# Must include: database URL, Keycloak URL, email config, etc.

# 5. Set environment variables (from secrets manager)
$env:KEYCLOAK_ADMIN_USER=$env:SIT_KEYCLOAK_ADMIN
$env:KEYCLOAK_ADMIN_PASSWORD=$env:SIT_KEYCLOAK_PASSWORD
$env:KEYCLOAK_CLIENT_SECRET=$env:SIT_CLIENT_SECRET
$env:DB_PASSWORD=$env:SIT_DB_PASSWORD
# ... other environment variables

# 6. Run with setup enabled (first time or when Keycloak config changes)
java -jar careq-sso-0.0.1-SNAPSHOT.jar `
  --spring.config.location=file:./application.properties `
  --keycloak.setup.enabled=true `
  --keycloak.setup.config=./setup.json

# 7. Run normally (subsequent starts)
java -jar careq-sso-0.0.1-SNAPSHOT.jar `
  --spring.config.location=file:./application.properties
```

**Windows (CMD):**
```cmd
REM 1. Create deployment directory
mkdir deployment-sit
cd deployment-sit

REM 2. Copy JAR file
copy ..\careq-sso\target\careq-sso-0.0.1-SNAPSHOT.jar .

REM 3. Copy SIT setup configuration
copy ..\config\sit.setup.json .\setup.json

REM 4. Create application.properties file (DevOps provides this)

REM 5. Set environment variables (from secrets manager)
set KEYCLOAK_ADMIN_USER=%SIT_KEYCLOAK_ADMIN%
set KEYCLOAK_ADMIN_PASSWORD=%SIT_KEYCLOAK_PASSWORD%
set KEYCLOAK_CLIENT_SECRET=%SIT_CLIENT_SECRET%
set DB_PASSWORD=%SIT_DB_PASSWORD%

REM 6. Run with setup enabled
java -jar careq-sso-0.0.1-SNAPSHOT.jar --spring.config.location=file:./application.properties --keycloak.setup.enabled=true --keycloak.setup.config=./setup.json

REM 7. Run normally
java -jar careq-sso-0.0.1-SNAPSHOT.jar --spring.config.location=file:./application.properties
```

#### Production Environment

**Linux/Mac:**
```bash
# 1. Create deployment directory
mkdir deployment-prod
cd deployment-prod

# 2. Copy JAR file
cp ../careq-sso/target/careq-sso-0.0.1-SNAPSHOT.jar .

# 3. Copy production setup configuration
cp ../config/prod.setup.json ./setup.json

# 4. Create application.properties file (DevOps provides this)
# Must include: database URL, Keycloak URL, email config, etc.
# See dev example above for reference

# 5. Set environment variables (from secrets manager)
export KEYCLOAK_ADMIN_USER=${PROD_KEYCLOAK_ADMIN}
export KEYCLOAK_ADMIN_PASSWORD=${PROD_KEYCLOAK_PASSWORD}
export KEYCLOAK_CLIENT_SECRET=${PROD_CLIENT_SECRET}
export DB_PASSWORD=${PROD_DB_PASSWORD}
# ... other environment variables

# 6. Run with setup enabled (first time or when Keycloak config changes)
java -jar careq-sso-0.0.1-SNAPSHOT.jar \
  --spring.config.location=file:./application.properties \
  --keycloak.setup.enabled=true \
  --keycloak.setup.config=./setup.json

# 7. Run normally (subsequent starts)
java -jar careq-sso-0.0.1-SNAPSHOT.jar \
  --spring.config.location=file:./application.properties
```

**Windows (PowerShell):**
```powershell
# 1. Create deployment directory
mkdir deployment-prod
cd deployment-prod

# 2. Copy JAR file
copy ..\careq-sso\target\careq-sso-0.0.1-SNAPSHOT.jar .

# 3. Copy production setup configuration
copy ..\config\prod.setup.json .\setup.json

# 4. Create application.properties file (DevOps provides this)
# Must include: database URL, Keycloak URL, email config, etc.

# 5. Set environment variables (from secrets manager)
$env:KEYCLOAK_ADMIN_USER=$env:PROD_KEYCLOAK_ADMIN
$env:KEYCLOAK_ADMIN_PASSWORD=$env:PROD_KEYCLOAK_PASSWORD
$env:KEYCLOAK_CLIENT_SECRET=$env:PROD_CLIENT_SECRET
$env:DB_PASSWORD=$env:PROD_DB_PASSWORD
# ... other environment variables

# 6. Run with setup enabled (first time or when Keycloak config changes)
java -jar careq-sso-0.0.1-SNAPSHOT.jar `
  --spring.config.location=file:./application.properties `
  --keycloak.setup.enabled=true `
  --keycloak.setup.config=./setup.json

# 7. Run normally (subsequent starts)
java -jar careq-sso-0.0.1-SNAPSHOT.jar `
  --spring.config.location=file:./application.properties
```

**Windows (CMD):**
```cmd
REM 1. Create deployment directory
mkdir deployment-prod
cd deployment-prod

REM 2. Copy JAR file
copy ..\careq-sso\target\careq-sso-0.0.1-SNAPSHOT.jar .

REM 3. Copy production setup configuration
copy ..\config\prod.setup.json .\setup.json

REM 4. Create application.properties file (DevOps provides this)

REM 5. Set environment variables (from secrets manager)
set KEYCLOAK_ADMIN_USER=%PROD_KEYCLOAK_ADMIN%
set KEYCLOAK_ADMIN_PASSWORD=%PROD_KEYCLOAK_PASSWORD%
set KEYCLOAK_CLIENT_SECRET=%PROD_CLIENT_SECRET%
set DB_PASSWORD=%PROD_DB_PASSWORD%

REM 6. Run with setup enabled
java -jar careq-sso-0.0.1-SNAPSHOT.jar --spring.config.location=file:./application.properties --keycloak.setup.enabled=true --keycloak.setup.config=./setup.json

REM 7. Run normally
java -jar careq-sso-0.0.1-SNAPSHOT.jar --spring.config.location=file:./application.properties
```

## Important Notes

### When to Use `--keycloak.setup.enabled=true`

Use this flag when:
- **First deployment** to a new environment
- **Keycloak configuration changes** (new roles, clients, realm settings)
- **After Keycloak reset** or data loss

Do NOT use this flag for:
- Normal application restarts
- Application updates that don't change Keycloak config

### Environment Variables

All sensitive data MUST be provided via environment variables:

**Required for all environments:**
- `KEYCLOAK_ADMIN_USER` - Keycloak admin username
- `KEYCLOAK_ADMIN_PASSWORD` - Keycloak admin password
- `KEYCLOAK_CLIENT_SECRET` - OAuth2 client secret
- `DB_PASSWORD` - Database password
- `MAIL_PASSWORD` - Email server password

**Additional for SIT/Production:**
- `DB_URL` - Database connection URL
- `DB_USERNAME` - Database username
- `KEYCLOAK_URL` - Keycloak server URL
- `KEYCLOAK_ISSUER_URI` - JWT issuer URI
- `KEYCLOAK_JWK_URI` - JWK set URI
- `CORS_ORIGINS` - Allowed CORS origins
- `MAIL_HOST` - Email server host
- `MAIL_PORT` - Email server port
- `MAIL_USERNAME` - Email username
- `TWILIO_ACCOUNT_SID` - Twilio account SID
- `TWILIO_AUTH_TOKEN` - Twilio auth token
- `TWILIO_PHONE_NUMBER` - Twilio phone number

### Configuration File Customization

Before deploying to SIT or Production:

1. **Update `sit.setup.json` / `prod.setup.json`:**
   - Replace `sit.careq.example.com` with actual SIT domain
   - Replace `careq.example.com` with actual production domain
   - Update redirect URIs and web origins

2. **Update `sit.application.properties` / `prod.application.properties`:**
   - Verify all placeholder URLs are replaced
   - Ensure database connection strings are correct
   - Confirm email server settings

### Security Best Practices

1. **Never commit sensitive data** to version control
2. **Use secrets manager** (AWS Secrets Manager, Azure Key Vault, etc.) for production
3. **Rotate secrets regularly** (passwords, client secrets, API keys)
4. **Limit access** to configuration files in production
5. **Use HTTPS** for all SIT and production URLs
6. **Enable SSL/TLS** for database and email connections in production

### Troubleshooting

**Issue: "Failed to connect to Keycloak"**
- Verify Keycloak is running and accessible
- Check `KEYCLOAK_URL` environment variable
- Verify admin credentials are correct

**Issue: "Database connection failed"**
- Verify database is running
- Check `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` environment variables
- Ensure database firewall allows connections

**Issue: "Realm already exists"**
- This is normal - setup is idempotent
- The application will update existing configuration
- No action needed

**Issue: "Client secret mismatch"**
- Verify `KEYCLOAK_CLIENT_SECRET` matches the secret in Keycloak
- Check environment variable is set correctly

## Support

For issues or questions, contact the development team.
