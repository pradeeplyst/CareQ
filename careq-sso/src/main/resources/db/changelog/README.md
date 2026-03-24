# CareQ Database Changelog Documentation

## Overview

This directory contains Liquibase database migration scripts for the CareQ Healthcare Management System (v4.0.2). All database changes are version-controlled and executed through Liquibase to ensure consistency across environments.

**Architecture:** Modular changelog structure with a master file that includes separate changeset XML files, each referencing SQL script files.

## Directory Structure

```
db/
├── changelog/
│   ├── db.changelog-master.xml          # Master file - includes all changesets
│   ├── README.md                        # This documentation file
│   └── changesets/
│       ├── 01-initial-schema.xml        # Changeset 01 definition
│       ├── 02-seed-notification-templates.xml  # Changeset 02 definition
│       └── 03-seed-system-config.xml    # Changeset 03 definition
└── migration/
    ├── V1__initial_schema.sql           # SQL script for initial schema
    ├── V2__seed_notification_templates.sql  # SQL script for notification templates
    └── V3__seed_system_config.sql       # SQL script for system configuration
```

**Key Points:**
- ✅ **Master file** includes all changeset XML files
- ✅ **Separate changeset XML files** for better organization
- ✅ **Separate SQL files** for actual database changes
- ✅ Each changeset XML references its SQL file via `<sqlFile>` tag
- ✅ Modular structure makes it easy to add new changesets

## Architecture Flow

```
db.changelog-master.xml
    ├─ includes → changesets/01-initial-schema.xml
    │                └─ references → migration/V1__initial_schema.sql
    │
    ├─ includes → changesets/02-seed-notification-templates.xml
    │                └─ references → migration/V2__seed_notification_templates.sql
    │
    └─ includes → changesets/03-seed-system-config.xml
                     └─ references → migration/V3__seed_system_config.sql
```

## Changeset Structure

Each changeset XML file follows this structure:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<databaseChangeLog ...>
    
    <changeSet id="unique-id" author="durairaj" context="schema|seed-data">
        
        <!-- Preconditions: Define what must be true before execution -->
        <preConditions onFail="HALT|MARK_RAN" onFailMessage="Descriptive error message">
            <and>
                <tableExists tableName="table_name"/>
                <sqlCheck expectedResult="0">SELECT COUNT(*) FROM table_name</sqlCheck>
            </and>
        </preConditions>

        <!-- Execute SQL File -->
        <sqlFile 
            path="db/migration/V#__script_name.sql" 
            relativeToChangelogFile="false" 
            endDelimiter=";"
            splitStatements="true"
            stripComments="true"/>

        <!-- Rollback: Define how to undo this changeset -->
        <rollback>
            DROP TABLE IF EXISTS table_name CASCADE;
        </rollback>

        <!-- Comments: Describe what this changeset does -->
        <comment>
            Detailed description of the changeset purpose and contents
        </comment>

    </changeSet>

</databaseChangeLog>
```

## Changeset Details

### 01 - Initial Schema
- **File:** `changesets/01-initial-schema.xml`
- **SQL Script:** `migration/V1__initial_schema.sql`
- **Author:** Durairaj (CareQ Development Team)
- **Context:** `schema`
- **Purpose:** Creates foundational database schema
- **Tables Created:**
  - `organization` - Multi-tenant organization management
  - `user` - User profiles with Keycloak integration
  - `system_config` - Dynamic system configuration
  - `notification_type` - Notification categories
  - `notification_template` - Email/SMS templates
  - `user_audit` - Security and activity tracking

**Preconditions:**
- All tables must NOT exist (first-time installation)
- Uses `onFail="MARK_RAN"` to skip if already exists

**Rollback:**
- Drops all tables in reverse dependency order

### 02 - Seed Notification Templates
- **File:** `changesets/02-seed-notification-templates.xml`
- **SQL Script:** `migration/V2__seed_notification_templates.sql`
- **Author:** Durairaj (CareQ Development Team)
- **Context:** `seed-data`
- **Purpose:** Seeds notification system with predefined templates
- **Dependencies:** 01-initial-schema

**Preconditions:**
- `notification_type` and `notification_template` tables must exist
- Both tables must be empty (first-time seed only)
- Uses `onFail="HALT"` to stop execution if preconditions fail

**Rollback:**
- Deletes all seeded notification data

### 03 - Seed System Configuration
- **File:** `changesets/03-seed-system-config.xml`
- **SQL Script:** `migration/V3__seed_system_config.sql`
- **Author:** Durairaj (CareQ Development Team)
- **Context:** `seed-data`
- **Purpose:** Seeds system configuration with default settings
- **Dependencies:** 01-initial-schema

**Preconditions:**
- `organization` and `system_config` tables must exist
- At least one organization must exist
- `system_config` table must be empty
- Uses `onFail="HALT"` to stop execution if preconditions fail

**Rollback:**
- Deletes all seeded configuration data

## Precondition Strategies

### onFail Options

| Option | Behavior | Use Case |
|--------|----------|----------|
| `HALT` | Stop execution immediately | Critical changes that must succeed |
| `MARK_RAN` | Mark as executed and continue | Optional changes, idempotent operations |
| `WARN` | Log warning and continue | Non-critical validations |

### Common Precondition Checks

```xml
<!-- Check if table exists -->
<tableExists tableName="table_name"/>

<!-- Check if table doesn't exist -->
<not><tableExists tableName="table_name"/></not>

<!-- Check if table is empty -->
<sqlCheck expectedResult="0">SELECT COUNT(*) FROM table_name</sqlCheck>

<!-- Check if data exists -->
<sqlCheck expectedResult="1">
    SELECT CASE WHEN COUNT(*) > 0 THEN 1 ELSE 0 END FROM table_name
</sqlCheck>
```

## Running Migrations

### Development Environment

```bash
# Run all pending migrations
mvn liquibase:update

# Rollback last changeset
mvn liquibase:rollback -Dliquibase.rollbackCount=1

# Generate SQL without executing
mvn liquibase:updateSQL

# Validate changelog
mvn liquibase:validate

# Run only schema context
mvn liquibase:update -Dliquibase.contexts=schema

# Run only seed-data context
mvn liquibase:update -Dliquibase.contexts=seed-data
```

### Application Startup

Liquibase is configured to run automatically on application startup via Spring Boot:

```properties
spring.liquibase.enabled=true
spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml
```

## Best Practices

### 1. Never Modify Executed Changesets
Once a changeset has been executed in any environment, never modify it. Create a new changeset instead.

### 2. Use Descriptive IDs
- Format: `##-descriptive-name`
- Example: `01-initial-schema`, `04-add-user-roles`

### 3. Always Include Preconditions
- Prevents accidental re-execution
- Validates database state before changes
- Provides clear error messages

### 4. Always Include Rollback
- Enables safe rollback of changes
- Required for production deployments
- Test rollback in development

### 5. Use Contexts
- `context="schema"` - Schema changes
- `context="seed-data"` - Initial data seeding
- `context="test-data"` - Test data (excluded in production)

### 6. Document Everything
- Add comments explaining the purpose
- Include author and date
- List dependencies
- Describe what tables/data are affected

### 7. Modular Organization
- Keep changesets in separate files for better version control
- Use meaningful file names
- Group related changes together

## Adding New Changesets

To add a new changeset:

1. **Create SQL script** in `migration/` folder:
   ```
   V4__add_appointments_table.sql
   ```

2. **Create changeset XML** in `changesets/` folder:
   ```xml
   <!-- 04-add-appointments-table.xml -->
   <changeSet id="04-add-appointments-table" author="yourname" context="schema">
       <preConditions onFail="MARK_RAN" onFailMessage="...">
           <not><tableExists tableName="appointment"/></not>
       </preConditions>
       <sqlFile path="db/migration/V4__add_appointments_table.sql" .../>
       <rollback>DROP TABLE IF EXISTS appointment CASCADE;</rollback>
       <comment>Adds appointments table</comment>
   </changeSet>
   ```

3. **Include in master** changelog:
   ```xml
   <include file="db/changelog/changesets/04-add-appointments-table.xml" relativeToChangelogFile="false"/>
   ```

## Troubleshooting

### Changeset Already Executed
If you need to re-run a changeset:
```sql
DELETE FROM databasechangelog WHERE id = 'changeset-id';
```

### Failed Changeset
Check the `databasechangeloglock` table:
```sql
SELECT * FROM databasechangeloglock;
-- If locked, release it:
UPDATE databasechangeloglock SET locked = false;
```

### Validation Errors
```bash
# Clear checksums (use with caution)
mvn liquibase:clearCheckSums
```

## Version History

| Version | Date | Author | Description |
|---------|------|--------|-------------|
| 4.0.2 | 2026-02-10 | Durairaj | Enhanced changelog with comprehensive preconditions and error handling |
| 1.0.0 | 2026-01-15 | CareQ Team | Initial database schema |

## Contact

For questions or issues with database migrations, contact:
- **Team:** CareQ Development Team
- **Project:** CareQ Healthcare Management System v4.0.2
