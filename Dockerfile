FROM eclipse-temurin:21-jdk
WORKDIR /app
COPY NexusDispatchEngine.java .
COPY schedule_state.json .
COPY disruption_event.json .
RUN javac NexusDispatchEngine.java
CMD ["java", "NexusDispatchEngine"]