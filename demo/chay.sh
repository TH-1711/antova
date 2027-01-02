#!/bin/bash
# Mở demo ở http://127.0.0.1:18200 . Dừng bằng Ctrl+C.
cd "$(dirname "$0")" && exec ../ai-service/.venv/bin/python -m uvicorn may_chu:app --host 127.0.0.1 --port 18200 --log-level warning
