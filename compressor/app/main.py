from fastapi import FastAPI
from app.routes import health, compress, embed

app = FastAPI(title="Omrix Compressor")

app.include_router(health.router)
app.include_router(compress.router)
app.include_router(embed.router)