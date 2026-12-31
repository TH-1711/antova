#!/bin/bash
# Chấm bộ đo 50 ca trên SmartBot. Ví dụ: ./chay.sh   ./chay.sh --cach mot-ai   ./chay.sh --lan 1 --ca C01 C14
cd "$(dirname "$0")" && exec ../../ai-service/.venv/bin/python cham.py "$@"
