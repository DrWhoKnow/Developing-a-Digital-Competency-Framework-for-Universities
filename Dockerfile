# Một dịch vụ: máy chủ Java phục vụ cả API lẫn giao diện trong frontend/.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY backend/pom.xml .
COPY backend/src ./src
# Test cần Docker (Testcontainers) nên chạy trên máy lập trình, không chạy lúc build.
RUN mvn -B -q package -DskipTests
# Tách jar thành app.jar + lib/ để JVM nạp lớp nhanh hơn.
RUN cp target/*.jar app.jar && java -Djarmode=tools -jar app.jar extract --destination out

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/out ./
# Gói Free của nhà cung cấp chỉ chờ 30 giây. Khởi động thử một lần lúc build (không cần database)
# để ghi sẵn các lớp đã nạp vào app.jsa, lần chạy thật đọc lại từ đó.
RUN java -XX:ArchiveClassesAtExit=app.jsa -Dspring.context.exit=onRefresh -Dspring.flyway.enabled=false -jar app.jar > /dev/null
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
CMD ["sh", "-c", "if [ -n \"$GEMINI_API_KEY\" ]; then umask 077; printf %s \"$GEMINI_API_KEY\" > /tmp/gemini.key; export GEMINI_KEY_FILE=/tmp/gemini.key; unset GEMINI_API_KEY; fi; exec java -XX:SharedArchiveFile=app.jsa -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -XX:MaxRAMPercentage=50 -jar app.jar"]
