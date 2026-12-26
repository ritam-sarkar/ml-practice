import chromadb
from langchain_community.embeddings import FastEmbedEmbeddings

embeddings = FastEmbedEmbeddings(model_name="BAAI/bge-small-en-v1.5")

client = chromadb.PersistentClient(path="./chroma_db")
collection = client.get_or_create_collection(
    name="company_docs_fastembed",
    configuration={"hnsw": {"space": "cosine"}},
)

# 1. Store documents with metadata
documents = [
    "Employees get 10 sick leaves per year.",
    "Employees get 8 casual leaves per year.",
    "Laptops must be locked when unattended.",
    "Passwords must be changed every 90 days.",
]
metadatas = [
    {"department": "HR", "year": 2025},
    {"department": "HR", "year": 2026},
    {"department": "IT", "year": 2025},
    {"department": "IT", "year": 2026},
]

collection.upsert(
    ids=[f"doc-{i}" for i in range(len(documents))],
    documents=documents,
    metadatas=metadatas,
    embeddings=embeddings.embed_documents(documents),
)

# 2. Get all documents, embeddings and metadata
data = collection.get(include=["documents", "embeddings", "metadatas"])

print("\n--- All records ---")
for id_, doc, emb, meta in zip(
    data["ids"], data["documents"], data["embeddings"], data["metadatas"]
):
    print(id_, "|", doc, "|", meta)
    print("   dimensions:", len(emb), "first 5:", emb[:5])


def search(title, query, where=None):
    results = collection.query(
        query_embeddings=[embeddings.embed_query(query)],
        n_results=2,
        where=where,
    )
    print(f"\n--- {title} ---")
    for doc, meta, dist in zip(
        results["documents"][0],
        results["metadatas"][0],
        results["distances"][0],
    ):
        print(f"{dist:.3f} | {doc} | {meta}")


question = "How many days off if I am ill?"

# 3. Similarity search
search("Similarity search", question)

# 4. Similarity search + metadata filter
search("Only HR", question, where={"department": "HR"})
search("IT and 2026", question,
       where={"$and": [{"department": "IT"}, {"year": {"$gte": 2026}}]})

# 5. Metadata filtering only
print("\n--- All 2025 documents ---")
print(collection.get(where={"year": 2025})["documents"])
