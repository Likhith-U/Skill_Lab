
from multiprocessing import context

from fastapi import FastAPI, UploadFile, File, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pypdf import PdfReader
from sentence_transformers import SentenceTransformer
from sklearn.metrics.pairwise import cosine_similarity
from pydantic import BaseModel
import io

app = FastAPI(title="Policy and Contract Q&A")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)

model = SentenceTransformer("all-MiniLM-L6-v2")
document_chunks = []
document_name = ""

class Question(BaseModel):
    question: str

@app.get("/")
def home():
    return {"message": "Policy & Contract Q&A Backend Running"}

@app.post("/upload")
async def upload_pdf(file: UploadFile = File(...)):
    global document_chunks, document_name

    if not file.filename.lower().endswith(".pdf"):
        raise HTTPException(400, "Please upload a PDF file")

    try:
        content = await file.read()
        reader = PdfReader(io.BytesIO(content))

        text = "\n".join(
            page.extract_text() or "" for page in reader.pages
        )

        if not text.strip():
            raise HTTPException(400, "No readable text found in PDF")

        words = text.split()
        document_chunks = [
            " ".join(words[i:i + 150])
            for i in range(0, len(words), 120)
        ]

        document_name = file.filename

        return {
            "message": "Document uploaded successfully",
            "filename": document_name,
            "chunks": len(document_chunks)
        }

    except HTTPException:
        raise
    except Exception as e:
        raise HTTPException(500, str(e))

@app.post("/ask")
def ask_question(data: Question):
    if not document_chunks:
        raise HTTPException(400, "Upload a PDF first")

    if not data.question.strip():
        raise HTTPException(400, "Enter a question")

    question_embedding = model.encode([data.question])
    chunk_embeddings = model.encode(document_chunks)

    scores = cosine_similarity(
        question_embedding, chunk_embeddings
    )[0]

    best_indices = scores.argsort()[-3:][::-1]

    context = "\n".join(
        document_chunks[i] for i in best_indices
    )
    print("QUESTION:", data.question)
    print("RETRIEVED CONTEXT:", context)

    return {
        "question": data.question,
        "document": document_name,
        "answer": (
            "Relevant information found in your document:\n\n"
            + context
        )
    }
