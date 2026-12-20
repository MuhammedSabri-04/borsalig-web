# Jar burada derlenmez: pipeline'ın Build aşaması üretir, testlerden geçen jar aynen kopyalanır.
# Yerelde önce: .\mvnw.cmd package -DskipTests
FROM eclipse-temurin:21-jre
WORKDIR /app

# Uygulama root ile değil, yetkisi kısıtlı bir kullanıcıyla çalışır.
RUN useradd --system --no-create-home borsalig
USER borsalig

COPY target/borsalig.jar app.jar

# Pipeline commit numarasını verir, /actuator/info canlıdaki sürümü bununla gösterir.
ARG GIT_COMMIT=local
ENV APP_COMMIT=${GIT_COMMIT}

# Heap, container belleğinin en fazla yarısı olur. Kalanı JVM'in heap dışı kullanımı içindir (Render: 512 MB).
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=50", "-jar", "app.jar"]
