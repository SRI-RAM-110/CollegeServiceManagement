package com.nec.collegeservices.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

/**
 * Validates that the application is configured strictly to connect to the authoritative
 * MongoDB Atlas cloud database in production/default mode, and strictly to the local
 * isolated 'collegeservices_test' database when the 'isolated-test' profile is active.
 */
@Configuration
public class MongoAtlasConfigurationValidator {

    private static final Logger logger = LoggerFactory.getLogger(MongoAtlasConfigurationValidator.class);
    public static final String REQUIRED_DATABASE_NAME = "collegeservices_db";
    public static final String ISOLATED_TEST_DATABASE_NAME = "collegeservices_test";

    @Autowired(required = false)
    private Environment environment;

    @PostConstruct
    public void validateConfiguration() {
        if (environment == null) {
            return;
        }
        String mongoUri = environment.getProperty("spring.data.mongodb.uri");
        if (environment.acceptsProfiles(Profiles.of("isolated-test"))) {
            validateIsolatedTestUri(mongoUri);
        } else {
            validateMongoUri(mongoUri);
        }
    }

    public void validateIsolatedTestUri(String mongoUri) {
        if (mongoUri == null || mongoUri.trim().isEmpty()) {
            throw new IllegalStateException(
                    "ISOLATED-TEST GUARD: spring.data.mongodb.uri is mandatory in isolated-test mode " +
                    "and must target local MongoDB database '" + ISOLATED_TEST_DATABASE_NAME + "'."
            );
        }

        String normalized = mongoUri.trim().toLowerCase();

        if (normalized.startsWith("mongodb+srv://") || normalized.contains("mongodb.net")) {
            throw new IllegalStateException(
                    "ISOLATED-TEST VIOLATION: MongoDB Atlas URI is strictly prohibited in isolated-test mode."
            );
        }

        if (!normalized.contains("localhost") && !normalized.contains("127.0.0.1")) {
            throw new IllegalStateException(
                    "ISOLATED-TEST VIOLATION: Only local MongoDB (localhost / 127.0.0.1) is permitted in isolated-test mode."
            );
        }

        if (normalized.contains("/" + REQUIRED_DATABASE_NAME)) {
            throw new IllegalStateException(
                    "ISOLATED-TEST VIOLATION: Production database '" + REQUIRED_DATABASE_NAME + "' is strictly prohibited in isolated-test mode."
            );
        }

        if (!normalized.contains("/" + ISOLATED_TEST_DATABASE_NAME)) {
            throw new IllegalStateException(
                    "ISOLATED-TEST VIOLATION: Isolated test execution must target '/" + ISOLATED_TEST_DATABASE_NAME + "'."
            );
        }

        logger.info("Isolated test MongoDB configuration verified (local-only database: {}).",
                ISOLATED_TEST_DATABASE_NAME);
    }

    public void validateMongoUri(String mongoUri) {
        if (mongoUri == null || mongoUri.trim().isEmpty()) {
            throw new IllegalStateException(
                    "CRITICAL CONFIGURATION ERROR: MONGODB_URI is mandatory. " +
                    "The application must connect to the authoritative MongoDB Atlas cloud database. " +
                    "Local MongoDB fallback has been eliminated. Configure MONGODB_URI in environment variables " +
                    "or application-local.properties."
            );
        }

        String normalized = mongoUri.trim().toLowerCase();

        // 1. Prohibit local MongoDB hosts
        if (normalized.contains("localhost") || normalized.contains("127.0.0.1") || normalized.contains("::1")) {
            throw new IllegalStateException(
                    "CRITICAL ARCHITECTURE VIOLATION: Local MongoDB connections are strictly prohibited. " +
                    "The application must connect exclusively to MongoDB Atlas (mongodb+srv://...). " +
                    "Prohibited localhost/127.0.0.1 host detected in spring.data.mongodb.uri."
            );
        }

        // 2. Validate scheme
        if (!normalized.startsWith("mongodb+srv://") && !normalized.startsWith("mongodb://")) {
            throw new IllegalStateException(
                    "CRITICAL CONFIGURATION ERROR: Invalid MongoDB connection URI format. " +
                    "Expected connection scheme 'mongodb+srv://' or 'mongodb://'."
            );
        }

        // 3. Validate database name
        if (!normalized.contains("/" + REQUIRED_DATABASE_NAME)) {
            throw new IllegalStateException(String.format(
                    "CRITICAL CONFIGURATION ERROR: Invalid MongoDB database name. " +
                    "The application must connect to the authoritative '%s' database. " +
                    "Ensure the URI path specifies '/%s'.",
                    REQUIRED_DATABASE_NAME, REQUIRED_DATABASE_NAME
            ));
        }

        logger.info("MongoDB Atlas connection configuration verified successfully (Atlas-only architecture, database: {}).",
                REQUIRED_DATABASE_NAME);
    }

    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }
}
