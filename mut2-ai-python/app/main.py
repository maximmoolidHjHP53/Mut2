from fastapi import FastAPI

app = FastAPI(title="Mut2 AI service")


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}
