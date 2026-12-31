# Một dịch vụ: máy chủ Java phục vụ cả API lẫn giao diện trong frontend/.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY backend/pom.xml .
COPY backend/src ./src
# Test cần Docker (Testcontainers) nên chạy trên máy lập trình, không chạy lúc build.
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/target/*.jar app.jar
COPY frontend ./frontend
# Chạy sau proxy HTTPS của nhà cung cấp.
ENV SERVER_ADDRESS=0.0.0.0 \
    PORT=3000 \
    FRONTEND_DIR=/app/frontend/ \
    SERVER_FORWARD_HEADERS_STRATEGY=framework \
    SERVER_SERVLET_SESSION_COOKIE_SECURE=true
EXPOSE 3000
USER 10001
# Máy chủ đọc khóa Gemini từ tệp; trên mạng khóa đưa vào bằng biến GEMINI_API_KEY.
CMD ["sh", "-c", "if [ -n \"$GEMINI_API_KEY\" ]; then umask 077; printf %s \"$GEMINI_API_KEY\" > /tmp/gemini.key; export GEMINI_KEY_FILE=/tmp/gemini.key; unset GEMINI_API_KEY; fi; exec java -XX:MaxRAMPercentage=75 -jar app.jar"]
