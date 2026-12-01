PYTHON ?= python3

.PHONY: dev test test-python test-java test-react

react_frontend/node_modules: react_frontend/package-lock.json
	cd react_frontend && npm ci
	@touch $@

# Java backend on :8080 and Vite dev server on :5173 (proxies /api); Ctrl-C stops both.
dev: react_frontend/node_modules
	./scripts/dev.sh

test: test-python test-java test-react

test-python:
	$(PYTHON) -m pip install -q -r requirements.txt
	$(PYTHON) -m pytest tests/

test-java:
	cd java_target && ./mvnw -B verify

test-react: react_frontend/node_modules
	cd react_frontend && npm run lint && npm test && npm run build
