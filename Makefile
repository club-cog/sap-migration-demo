.PHONY: dev backend test test-java test-react e2e regression

react_frontend/node_modules: react_frontend/package-lock.json
	cd react_frontend && npm ci
	@touch $@

# Java backend on :8080 and Vite dev server on :5173 (proxies /api); Ctrl-C stops both.
dev: react_frontend/node_modules
	./scripts/dev.sh

# Java backend only, on :8080 (used by the Playwright e2e suite).
backend:
	cd java_target && ./mvnw -B spring-boot:run

test: test-java test-react

test-java:
	cd java_target && ./mvnw -B verify

test-react: react_frontend/node_modules
	cd react_frontend && npm run lint && npm test && npm run build

# Playwright e2e against the real Java backend and the built frontend (both started by Playwright).
e2e: react_frontend/node_modules
	cd react_frontend && npx playwright test

# Recorded regression cases only (also part of test-java); fails on any difference from the expected output.
regression:
	cd java_target && ./mvnw -B test -Dtest=RegressionCasesTest
