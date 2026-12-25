-- 1. Organizations
CREATE TABLE organizations (
                               id BIGINT NOT NULL AUTO_INCREMENT,
                               name VARCHAR(150) NOT NULL,
                               slug VARCHAR(100) NOT NULL,
                               status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
                               created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                               updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                                   ON UPDATE CURRENT_TIMESTAMP,

                               PRIMARY KEY (id),
                               CONSTRAINT uk_organizations_slug UNIQUE (slug)
);

-- 2. Roles
CREATE TABLE roles (
                       id BIGINT NOT NULL AUTO_INCREMENT,
                       name VARCHAR(50) NOT NULL,

                       PRIMARY KEY (id),
                       CONSTRAINT uk_roles_name UNIQUE (name)
);

-- 3. Management users
CREATE TABLE management_users (
                                  id BIGINT NOT NULL AUTO_INCREMENT,
                                  organization_id BIGINT,
                                  role_id BIGINT NOT NULL,
                                  username VARCHAR(100) NOT NULL,
                                  password_hash VARCHAR(255) NOT NULL,
                                  enabled BOOLEAN NOT NULL DEFAULT TRUE,
                                  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                                      ON UPDATE CURRENT_TIMESTAMP,

                                  PRIMARY KEY (id),
                                  CONSTRAINT uk_management_users_username UNIQUE (username),

                                  CONSTRAINT fk_management_users_organization
                                      FOREIGN KEY (organization_id)
                                          REFERENCES organizations(id),

                                  CONSTRAINT fk_management_users_role
                                      FOREIGN KEY (role_id)
                                          REFERENCES roles(id)
);

-- 4. API routes
CREATE TABLE api_routes (
                            id BIGINT NOT NULL AUTO_INCREMENT,
                            organization_id BIGINT NOT NULL,
                            route_id VARCHAR(100) NOT NULL,
                            name VARCHAR(150) NOT NULL,
                            path_pattern VARCHAR(500) NOT NULL,
                            target_base_url VARCHAR(500) NOT NULL,
                            target_path_prefix VARCHAR(500),
                            requests_per_minute INT NOT NULL,
                            response_timeout_ms INT NOT NULL,
                            idempotency_enabled BOOLEAN NOT NULL DEFAULT FALSE,
                            active BOOLEAN NOT NULL DEFAULT TRUE,
                            configuration_version BIGINT NOT NULL DEFAULT 1,
                            created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                                ON UPDATE CURRENT_TIMESTAMP,

                            PRIMARY KEY (id),

                            CONSTRAINT uk_api_routes_org_route
                                UNIQUE (organization_id, route_id),

                            CONSTRAINT fk_api_routes_organization
                                FOREIGN KEY (organization_id)
                                    REFERENCES organizations(id)
);

-- 5. Route allowed methods
CREATE TABLE route_allowed_methods (
                                       route_pk BIGINT NOT NULL,
                                       http_method VARCHAR(10) NOT NULL,

                                       PRIMARY KEY (route_pk, http_method),

                                       CONSTRAINT fk_route_allowed_methods_route
                                           FOREIGN KEY (route_pk)
                                               REFERENCES api_routes(id)
);

-- 6. Route header rules
CREATE TABLE route_header_rules (
                                    id BIGINT NOT NULL AUTO_INCREMENT,
                                    route_pk BIGINT NOT NULL,
                                    direction VARCHAR(20) NOT NULL,
                                    action VARCHAR(30) NOT NULL,
                                    header_name VARCHAR(150) NOT NULL,
                                    header_value VARCHAR(1000),
                                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                                        ON UPDATE CURRENT_TIMESTAMP,

                                    PRIMARY KEY (id),

                                    CONSTRAINT fk_route_header_rules_route
                                        FOREIGN KEY (route_pk)
                                            REFERENCES api_routes(id)
);

-- 7. Route configuration versions
CREATE TABLE route_configuration_versions (
                                              id BIGINT NOT NULL AUTO_INCREMENT,
                                              organization_id BIGINT NOT NULL,
                                              route_id BIGINT NOT NULL,
                                              version_number BIGINT NOT NULL,
                                              change_type VARCHAR(30) NOT NULL,
                                              configuration_snapshot JSON NOT NULL,
                                              created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                              PRIMARY KEY (id),

                                              CONSTRAINT uk_route_config_versions
                                                  UNIQUE (route_id, version_number),

                                              CONSTRAINT fk_route_config_versions_organization
                                                  FOREIGN KEY (organization_id)
                                                      REFERENCES organizations(id),

                                              CONSTRAINT fk_route_config_versions_route
                                                  FOREIGN KEY (route_id)
                                                      REFERENCES api_routes(id)
);

-- 8. Control plane audit records
CREATE TABLE control_plane_audit_records (
                                             id BIGINT NOT NULL AUTO_INCREMENT,
                                             organization_id BIGINT,
                                             actor VARCHAR(100) NOT NULL,
                                             action VARCHAR(50) NOT NULL,
                                             resource_type VARCHAR(50) NOT NULL,
                                             resource_id VARCHAR(100),
                                             correlation_id VARCHAR(100),
                                             duration_ms BIGINT,
                                             result VARCHAR(30) NOT NULL,
                                             details TEXT,
                                             created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                             PRIMARY KEY (id),

                                             CONSTRAINT fk_audit_records_organization
                                                 FOREIGN KEY (organization_id)
                                                     REFERENCES organizations(id)
);