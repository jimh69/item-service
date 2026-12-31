# Tech Context: Item Service API

## Technologies Used

### Core Framework
- **Java 21**: Modern LTS Java version with latest features and performance improvements
- **Spring Boot 4.1.4**: Framework for building production-ready applications (Spring Framework 7.0.x)
- **Spring Web**: RESTful web services support
- **Spring Validation**: Input validation using Jakarta Bean Validation
- **Spring Cloud 2025.1.6**: Configuration management and cloud-native features (compatible with Spring Boot 4.0.x and 4.1.x)

### Build & Dependencies
- **Maven 3.9.9**: Build automation and dependency management
- **Lombok 1.18.48**: Code generation to reduce boilerplate (getters, setters, constructors); version managed by Spring Boot parent
- **Spring Boot Starter Parent**: Parent POM for dependency management
- **Resilience4j 2.4.0**: Fault tolerance (circuit breaker, retry, rate limiter, bulkhead) via `resilience4j-spring-boot4` + `spring-boot-starter-aspectj`
- **Springdoc OpenAPI 3.1.1**: Swagger/OpenAPI documentation (built for Spring Boot 4.1.x)
- **dotenv-java 3.2.0**: Loads `.env` files into system properties
- **JaCoCo 0.8.16**: Test coverage reporting
- **properties-maven-plugin 1.5.0**: Reads `.env` as project properties during the build

### Development Tools
- **IntelliJ IDEA / VS Code**: IDE support with Spring Boot integration
- **Maven Wrapper**: Consistent build environment
- **Git**: Version control with GitHub integration

## Development Setup

### Prerequisites
- Java Development Kit (JDK) 21 or higher
- Apache Maven 3.6 or higher
- Git for version control

### Local Development
1. **Clone Repository**:
   ```bash
   git clone https://github.com/jimh69/item-service.git
   cd item-service
   ```

2. **Build Project**:
   ```bash
   mvn clean compile
   ```

3. **Run Application**:
   ```bash
   mvn spring-boot:run
   ```

4. **Access API**: http://localhost:8080

### Configuration
- **Application Properties**: `src/main/resources/application.properties`
- **Bootstrap Configuration**: `src/main/resources/bootstrap.yml`
- **Server Port**: 8080 (configurable)
- **Logging**: INFO level for application, UTC timezone for timestamps
- **Validation**: Enabled with exception throwing on validation failures
- **Spring Cloud Config**: Externalized configuration with retry mechanism

## Technical Constraints

### Performance Constraints
- **Memory Usage**: Database storage with efficient connection pooling
- **Concurrent Access**: Thread-safe operations using JPA transactions
- **Response Time**: Target <100ms for basic CRUD operations
- **Scalability**: Single instance, stateless design for horizontal scaling

### Security Constraints
- **Input Validation**: All inputs validated using Jakarta Bean Validation
- **Data Integrity**: UPC uniqueness enforced at repository level
- **Error Handling**: Graceful error responses without exposing internal details
- **Spring Security**: For authentication and authorization (OAuth2 Resource Server with JWT via Keycloak)

### Compatibility Constraints
- **Java Version**: Minimum Java 21 required
- **Spring Boot**: Version 4.1.4 with Jakarta EE support (OSS support until Jul 2027)
- **Spring Cloud**: Version 2025.1.6 for configuration management
- **Compatibility**: `resilience4j-bom` is imported before `spring-cloud-dependencies` so Resilience4j 2.4.0 wins over the 2.3.0 version managed by Spring Cloud 2025.1.x
- **Maven**: Compatible with Maven 3.6+
- **Database**: PostgreSQL with Spring Data JPA integration

## Dependencies

### Runtime Dependencies
- **Spring Boot Starter Web**: Web MVC framework and embedded Tomcat
- **Spring Boot Starter Validation**: Bean validation support
- **Spring Boot Starter Security**: Authentication and authorization (OAuth2 Resource Server with JWT via Keycloak)
- **Spring Cloud Starter Config**: Configuration management client
- **Spring Boot Starter Data JPA**: JPA repository support with PostgreSQL
- **Resilience4j Spring Boot 4 Starter**: Circuit breaker, retry, rate limiter, bulkhead annotations and configuration (`resilience4j-spring-boot4` 2.4.0)
- **Spring Boot Starter AspectJ**: Required for Resilience4j annotations on Spring Boot 4
- **Lombok**: Runtime dependency for generated code
- **Springdoc OpenAPI**: Swagger/OpenAPI documentation
- **dotenv-java**: Loads `.env` variables at startup

### Test Dependencies
- **Spring Boot Starter Test**: Testing utilities and frameworks
- **JUnit 5**: Unit testing framework
- **Mockito**: Mocking framework for unit tests

### Optional Dependencies (Future)
- **Spring Boot Actuator**: For monitoring and metrics
- **Docker**: For containerization

## Tool Usage Patterns

### Maven Commands
- **Build**: `mvn clean compile`
- **Test**: `mvn test`
- **Package**: `mvn package`
- **Run**: `mvn spring-boot:run`
- **Install**: `mvn install`

### Development Workflow
1. **Code Changes**: Edit source files in `src/main/java/`
2. **Compile**: `mvn compile` to check for compilation errors
3. **Test**: `mvn test` to run unit tests
4. **Run**: `mvn spring-boot:run` for local development
5. **Package**: `mvn package` for deployment artifacts

### IDE Integration
- **Spring Boot Dashboard**: View and manage Spring Boot applications
- **Lombok Plugin**: Required for proper IDE support
- **Maven Integration**: Automatic dependency resolution and build management
- **Hot Reload**: Spring Boot DevTools for faster development cycles

## Configuration Management

### Spring Cloud Config Integration
- **Config Server URL**: http://localhost:8888/config (configurable via CONFIG_SERVER_URI environment variable)
- **Environment**: dev profile
- **Application Name**: item-service
- **Authentication**: Basic auth via CONFIG_SERVER_USERNAME and CONFIG_SERVER_PASSWORD environment variables
- **Retry Configuration**: 12 attempts with exponential backoff (2s initial, 10s max, 1.5x multiplier)
- **Fail Fast**: Enabled (fails startup if config server unavailable)
- **Config Import**: Optional configserver import in application.yml

### Configuration Features
- **Externalized Configuration**: Spring Cloud Config for production environments
- **Environment Variables**: Support for environment-specific configuration
- **Graceful Degradation**: Optional config import allows application to start without config server
- **Connection Monitoring**: Spring Cloud Config client provides connection status logging

## Deployment Considerations

### Local Development
- **Embedded Server**: Tomcat server included in JAR
- **Configuration**: Environment-specific properties with Spring Cloud Config
- **Logging**: Console output with structured format using Logback
- **Monitoring**: Configuration status endpoints for operational visibility

### Production Deployment
- **JAR Packaging**: Self-contained executable JAR
- **Environment Variables**: Externalize configuration via Spring Cloud Config
- **Health Checks**: Ready for Spring Boot Actuator integration
- **Monitoring**: Comprehensive logging and configuration status endpoints
- **Configuration Management**: Externalized configuration with automatic refresh

### Production Readiness Features
- **Structured Logging**: Logback configuration with separate appenders for requests, responses, and service logs
- **Configuration Management**: Spring Cloud Config with retry mechanism and graceful degradation
- **Error Handling**: Comprehensive error responses with appropriate HTTP status codes
- **Documentation**: Swagger/OpenAPI integration for API documentation and testing
- **Health Monitoring**: Ready for Spring Boot Actuator integration for health checks and metrics

### Future Enhancements
- **Docker Support**: Containerization for consistent deployment
