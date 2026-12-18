import os
from pathlib import Path

from dotenv import load_dotenv

load_dotenv()

ROOT = Path(__file__).resolve().parent.parent
DATA_DIR = Path(os.getenv("DATA_DIR", ROOT / "data"))
CHROMA_DIR = str(os.getenv("CHROMA_DIR", ROOT / "chroma_db"))
COLLECTION = "docs"

# Remote, free-tier LLM (Groq). Model names change over time: if you get a
# "model not found" error, pick a current one from console.groq.com/docs/models
CHAT_MODEL = os.getenv("CHAT_MODEL", "llama-3.3-70b-versatile")

# Small embedding model run in-process via ONNX (no server, no API key).
EMBEDDING_MODEL = os.getenv("EMBEDDING_MODEL", "BAAI/bge-small-en-v1.5")

CHUNK_SIZE = 1000
CHUNK_OVERLAP = 150
TOP_K = 4
