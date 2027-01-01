.PHONY: up down logs health verify

up:
	docker compose -f deploy/docker-compose.yml up -d --wait

down:
	docker compose -f deploy/docker-compose.yml down

logs:
	docker compose -f deploy/docker-compose.yml logs -f

health:
	@curl -fsS -w '\nHTTP %{http_code}\n' http://localhost:9090/actuator/health >/dev/null
	@curl -fsS -w '\nHTTP %{http_code}\n' http://localhost:9090/actuator/health/liveness >/dev/null
	@curl -fsS -w '\nHTTP %{http_code}\n' http://localhost:9090/actuator/health/readiness >/dev/null
	@echo "Health OK"

verify: up
	docker compose -f deploy/docker-compose.yml ps --all