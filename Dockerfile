FROM eclipse-temurin:21-jdk-alpine

WORKDIR /workspace

RUN apk add --no-cache maven

CMD ["sh"]
