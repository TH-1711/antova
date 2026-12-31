# Bản đóng gói để deploy. Chạy trên máy thì vẫn dùng `npm run dev`.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src src
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
# Trong container phải nghe mọi địa chỉ. 10000 là cổng mặc định của Render.
ENV SERVER_ADDRESS=0.0.0.0 SERVER_PORT=10000
# Gói free chỉ có 512 MB.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60 -XX:+UseSerialGC"
USER 1000
EXPOSE 10000
ENTRYPOINT ["java", "-jar", "app.jar"]
