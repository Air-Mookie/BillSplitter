"""
BusGuide 서버 엔트리포인트
- 어르신 음성 질의를 받아 버스 안내를 반환하는 API 서버
"""
from fastapi import FastAPI
from dotenv import load_dotenv

load_dotenv()

app = FastAPI(
    title="BusGuide API",
    description="어르신 음성 기반 버스 안내 시스템 백엔드",
    version="1.0.0",
)


@app.get("/health")
async def health_check():
    """서버 상태 확인 — 키오스크 모니터링용"""
    return {"status": "ok"}
