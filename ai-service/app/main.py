from fastapi import FastAPI

from app.requirements.router import router as requirements_router

app = FastAPI(title="ANTOVA AI Service")
app.include_router(requirements_router)


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}
