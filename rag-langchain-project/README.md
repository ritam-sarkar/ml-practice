# RAG Pipeline with Python + LangChain (Free, Remote LLM)

A small, readable, end-to-end **Retrieval-Augmented Generation (RAG)** project. You drop your own documents (`.md`, `.txt`, `.pdf`) into a folder, index them once, and then ask questions in plain English. The answers come from **your documents**, with the sources shown.

- **LLM (answers):** Groq, a remote model on its free tier, accessed through `langchain-groq`
- **Embeddings:** `BAAI/bge-small-en-v1.5`, run locally in Python through FastEmbed (no server, no API key)
- **Vector database:** Chroma, stored in a local folder
- **Framework:** LangChain (LCEL, the LangChain Expression Language)

---

## Table of contents

1. [Motive of this project](#1-motive-of-this-project)
2. [What is RAG, and why does it exist?](#2-what-is-rag-and-why-does-it-exist)
3. [Key concepts in plain words](#3-key-concepts-in-plain-words)
4. [How this project works, step by step](#4-how-this-project-works-step-by-step)
5. [Project structure: which file does what](#5-project-structure-which-file-does-what)
6. [Setup](#6-setup)
7. [Usage](#7-usage)
8. [Configuration and tuning](#8-configuration-and-tuning)
9. [Understanding and debugging the output](#9-understanding-and-debugging-the-output)
10. [Troubleshooting](#10-troubleshooting)
11. [Privacy notes](#11-privacy-notes)
12. [Ideas for extending the project](#12-ideas-for-extending-the-project)
13. [Glossary](#13-glossary)

---

## 1. Motive of this project

This project is a **learning and testing example**. Its goals are:

1. **Show the complete RAG pipeline in the smallest readable form**: loading, chunking, embedding, storing, retrieving, prompting and generating, each in its own clearly named step.
2. **Cost nothing to try**: it uses a free-tier remote LLM and a free local embedding model, so you only need one free API key.
3. **Be a base you can modify**: swap the LLM, the embedding model, the vector store or the prompt without rewriting everything.
4. **Make the "magic" visible**: every answer is printed with the source files it was built from, so you can see *why* the model said what it said.

It is **not** a production system. It has no web UI, no user accounts, no evaluation suite and no caching. See [section 12](#12-ideas-for-extending-the-project) for how to grow it.

---

## 2. What is RAG, and why does it exist?

### The problem

Large language models (LLMs) are trained on a huge amount of public text, but they:

- **don't know your private data** (company handbook, your notes, your PDFs),
- **don't know anything newer** than their training data,
- **can make things up** ("hallucinate") when they don't know the answer.

You could paste your whole document into the prompt, but documents are often too long for the model's context window, and sending everything is slow and expensive.

### The idea behind RAG

**Retrieval-Augmented Generation** solves this in two moves:

1. **Retrieve**: find only the few pieces of your documents that are relevant to the question.
2. **Generate**: give those pieces to the LLM together with the question, and tell it to answer using only them.

Think of it as an **open-book exam**. The LLM is the student, your documents are the book, and the retriever is the index that finds the right pages quickly. The student doesn't have to memorise the book. It only has to read the right pages and write the answer.

### Why not fine-tune the model instead?

| | RAG | Fine-tuning |
|---|---|---|
| Add or change knowledge | Re-run ingestion (seconds) | Retrain (slow, costly) |
| Show sources | Yes, easily | No |
| Reduce made-up answers | Yes, by grounding in text | Not reliably |
| Needs training data and GPUs | No | Yes |

---

## 3. Key concepts in plain words

### Document
One loaded file (or one page of a PDF) with its text and **metadata** such as the source path.

### Chunk
A smaller piece of a document, around 1000 characters here. We split documents because:
- smaller pieces make retrieval **more precise** (a whole 50-page PDF is rarely all relevant),
- only a few chunks need to fit in the LLM prompt.

**Overlap** (150 characters here) means neighbouring chunks share some text, so a sentence cut at a boundary still appears whole in at least one chunk.

### Embedding
A list of numbers (a **vector**) that represents the *meaning* of a piece of text. An embedding model turns text into a vector so that texts with similar meaning end up with similar vectors, even if the words differ.

```
"How many vacation days do I get?"  ->  [0.12, -0.40, 0.07, ...]
"Employees receive 25 days of PTO"  ->  [0.11, -0.38, 0.09, ...]   <- close together
"Laptops must use disk encryption"  ->  [-0.55, 0.20, 0.31, ...]   <- far away
```

### Vector store (vector database)
A database that stores chunk vectors and can quickly answer: "which stored vectors are closest to this query vector?" This project uses **Chroma**, saved in the `chroma_db/` folder.

### Retriever
The component that takes a question, embeds it, asks the vector store for the closest chunks, and returns them. This project uses **MMR (Maximal Marginal Relevance)**. It fetches 20 candidates, then picks the 4 that are both relevant *and* different from each other, so you don't get four near-identical chunks.

### Prompt
The text sent to the LLM. Here it contains:
- instructions ("use only the context, say you don't know otherwise, cite sources"),
- the retrieved chunks, numbered `[1]`, `[2]`, ...,
- the user's question.

### LLM (generator)
The language model (Groq-hosted in this project) that reads the prompt and writes the answer.

### LCEL (LangChain Expression Language)
LangChain's way of connecting steps with the `|` pipe operator, for example `prompt | llm | parser`. The output of one step becomes the input of the next.

---

## 4. How this project works, step by step

There are **two phases**.

### Phase 1: Ingestion (run once, and again whenever your documents change)

```
 data/*.md, *.txt, *.pdf
          |
          v
   [1] LOAD      read files into Document objects
          |
          v
   [2] SPLIT     cut into ~1000-character chunks (150 overlap)
          |
          v
   [3] EMBED     turn each chunk into a vector (FastEmbed, local)
          |
          v
   [4] STORE     save vectors + text in Chroma (chroma_db/)
```

Command: `python main.py ingest`

### Phase 2: Question answering (every question)

```
 your question
      |
      v
 [1] EMBED the question (same embedding model as ingestion)
      |
      v
 [2] RETRIEVE  Chroma returns the top 4 relevant chunks (MMR)
      |
      v
 [3] BUILD PROMPT  instructions + numbered chunks + question
      |
      v
 [4] GENERATE  Groq LLM writes the answer (over the internet)
      |
      v
 answer + list of source files
```

Command: `python main.py ask "your question"`

### Important detail

The **same embedding model** must be used in both phases. Vectors from different models live in different "spaces" and can't be compared. If you change `EMBEDDING_MODEL`, re-run `ingest`.

### The LLM never sees all your documents

It only sees the 4 chunks retrieval picked for that one question. So **when an answer is wrong, the cause is usually retrieval** (the right chunk wasn't picked), not the LLM.

---

## 5. Project structure: which file does what

```
rag-langchain-project/
├── main.py                 # Command-line interface (entry point)
├── requirements.txt        # Python dependencies
├── .env.example            # Template for your API key and optional settings
├── .gitignore              # Keeps secrets and generated files out of git
├── README.md               # This file
├── data/
│   └── acme_handbook.md    # Sample document so the project works out of the box
├── src/
│   ├── __init__.py         # Makes src/ a Python package
│   ├── config.py           # All settings in one place
│   ├── ingest.py           # Phase 1: load, split, embed, store
│   └── chain.py            # Phase 2: retrieve, prompt, generate
└── chroma_db/              # Created by `ingest`: the vector database (not in git)
```

### `main.py`: the command-line interface
The file you run. It reads the command you typed and calls the right code.

| Command | What it does |
|---|---|
| `python main.py ingest` | Runs the ingestion pipeline (`src/ingest.py`) |
| `python main.py ask "question"` | Builds the RAG chain, asks one question, prints the answer and sources |
| `python main.py chat` | Interactive loop: keep asking questions until you type `exit` |
| `python main.py models` | Lists the Groq model IDs your API key can use |

It also contains `print_result()`, which prints the answer and a numbered list of the source files.

### `src/config.py`: settings
Loads `.env` (so `GROQ_API_KEY` becomes available) and defines:

| Setting | Default | Meaning |
|---|---|---|
| `DATA_DIR` | `data/` | Where your documents live |
| `CHROMA_DIR` | `chroma_db/` | Where the vector database is saved |
| `COLLECTION` | `docs` | Name of the collection inside Chroma |
| `CHAT_MODEL` | `openai/gpt-oss-20b` | The Groq LLM that writes answers |
| `EMBEDDING_MODEL` | `BAAI/bge-small-en-v1.5` | The local embedding model |
| `CHUNK_SIZE` | `1000` | Characters per chunk |
| `CHUNK_OVERLAP` | `150` | Characters shared between neighbouring chunks |
| `TOP_K` | `4` | How many chunks are given to the LLM |

`CHAT_MODEL` and `EMBEDDING_MODEL` can be overridden in `.env` without editing code.

### `src/ingest.py`: Phase 1 (building the knowledge base)

| Function | Job |
|---|---|
| `load_documents()` | Uses LangChain's `DirectoryLoader` to read all `.md`, `.txt` (via `TextLoader`) and `.pdf` (via `PyPDFLoader`, one Document per page) files under `data/` |
| `split_documents()` | Uses `RecursiveCharacterTextSplitter` to cut documents into chunks. It prefers to split on paragraph breaks, then lines, then sentences, then words, so chunks stay readable. `add_start_index=True` records where each chunk starts in its source |
| `ingest()` | Runs load, split, embed and store. It first deletes the old collection, so re-running never creates duplicates, then builds a fresh Chroma database with `Chroma.from_documents(...)` |

### `src/chain.py`: Phase 2 (answering questions)

| Piece | Job |
|---|---|
| `SYSTEM_PROMPT` | The instructions given to the LLM: answer only from the context, say "I don't know" if it's missing, cite sources as `[1]`, `[2]` |
| `format_docs()` | Turns the retrieved chunks into one numbered text block, each with its source path |
| `build_rag_chain()` | Opens the saved Chroma database, creates the MMR retriever, builds the prompt and the Groq LLM (`temperature=0` for stable, factual answers), and wires them together with LCEL |

The chain's structure:

```python
RunnableParallel(docs=retriever, question=RunnablePassthrough())   # fetch chunks + keep the question
    .assign(answer = format -> prompt -> llm -> StrOutputParser()) # generate the answer
```

The result is a dictionary: `{"question": ..., "docs": [chunks...], "answer": "..."}`. Returning `docs` alongside `answer` is what lets the CLI show sources.

### `data/acme_handbook.md`: sample data
A short fictional employee handbook (remote work, PTO, expenses, security) so you can test immediately. Replace or add to it with your own files.

### `requirements.txt`: dependencies

| Package | Why it's needed |
|---|---|
| `langchain`, `langchain-core` | The framework and its building blocks (prompts, runnables, parsers) |
| `langchain-community` | Document loaders and the FastEmbed wrapper |
| `langchain-groq` | The Groq chat model integration |
| `langchain-chroma`, `chromadb` | The Chroma vector store |
| `langchain-text-splitters` | `RecursiveCharacterTextSplitter` |
| `fastembed` | The local embedding model (runs with ONNX, no heavy PyTorch needed) |
| `pypdf` | Reads PDF files |
| `python-dotenv` | Loads `.env` |

### `.env.example` and `.env`
`.env.example` is a template. Copy it to `.env` and put your real `GROQ_API_KEY` in. **Never commit `.env`**; `.gitignore` already excludes it.

---

## 6. Setup

**Requirements:** Python 3.10 or newer, and internet access (for the Groq API and the one-time embedding model download).

```bash
# 1. Go into the project folder
cd rag-langchain-project

# 2. Create and activate a virtual environment
python -m venv venv
source venv/bin/activate          # Windows: venv\Scripts\activate

# 3. Install dependencies
pip install -r requirements.txt

# 4. Create your .env file
cp .env.example .env              # Windows: copy .env.example .env
```

Get a free API key from <https://console.groq.com> (sign up, then **API Keys**, then create one) and paste it into `.env`:

```
GROQ_API_KEY=gsk_your_key_here
```

The first `ingest` run downloads the small embedding model (roughly 100 MB) once. After that it is cached.

---

## 7. Usage

### Step 1: Index your documents
```bash
python main.py ingest
```
Expected output: how many documents were loaded, how many chunks they became, and where the index was saved.

### Step 2: Ask questions
```bash
python main.py ask "How many PTO days can I carry over?"
```
Example output:
```
Up to 5 unused PTO days can be carried over [1].

Sources:
  [1] /path/to/data/acme_handbook.md
  ...
```

### Step 3 (optional): Chat mode
```bash
python main.py chat
```
Each question is answered independently (there is no conversation memory yet). Type `exit` to quit.

### Using your own documents
1. Delete or keep `data/acme_handbook.md`.
2. Copy your `.md`, `.txt` or `.pdf` files into `data/` (subfolders are fine).
3. Run `python main.py ingest` again.

> Scanned PDFs that contain only images have no extractable text, so they will not work without OCR.

### List available models
```bash
python main.py models
```

---

## 8. Configuration and tuning

RAG quality depends mostly on retrieval. These are the main knobs, all in `src/config.py` (**re-run `ingest` after changing chunk settings or the embedding model**).

| Symptom | What to try |
|---|---|
| Answers miss details that are in your documents | Increase `TOP_K` (for example 6 to 8) or reduce `CHUNK_SIZE` |
| Answers are vague or mix unrelated topics | Reduce `CHUNK_SIZE` (for example 500 to 700) so chunks are more focused |
| Answers lose context (a chunk begins mid-thought) | Increase `CHUNK_OVERLAP` |
| The model says "I don't know" even though the info exists | Check which chunks were retrieved (see next section) and adjust the settings above |
| You want stricter or looser answers | Edit `SYSTEM_PROMPT` in `src/chain.py` |
| Retrieval returns near-duplicate chunks | Keep `search_type="mmr"`, or raise `fetch_k` in `chain.py` |

To switch the LLM, set `CHAT_MODEL` in `.env`. To use a different provider, replace `ChatGroq` in `src/chain.py` with another LangChain chat model (for example `ChatAnthropic`, `ChatOpenAI` or `ChatGoogleGenerativeAI`). The rest of the pipeline stays the same.

---

## 9. Understanding and debugging the output

To see **exactly what the model was given**, add this line inside `print_result()` in `main.py`:

```python
from src.chain import format_docs
print(format_docs(result["docs"]))
```

This prints the 4 chunks that were sent to the LLM. If the answer you expected isn't in them, the problem is retrieval (chunking, `TOP_K`, or the embedding model). If it is in them but the answer is still wrong, the problem is the prompt or the LLM.

The numbers in the answer (`[1]`, `[2]`) match the numbered "Sources" list printed under it.

---

## 10. Troubleshooting

| Error | Cause and fix |
|---|---|
| `model_not_found` (404) | Groq retired or renamed the model. Run `python main.py models`, pick a chat model, and set `CHAT_MODEL` in `.env`. Skip IDs containing `whisper`, `orpheus` or `guard` |
| `401 Unauthorized` / invalid API key | `GROQ_API_KEY` is missing or wrong. Check `.env` is in the project root and has no extra spaces or quotes |
| `429` rate limit | You hit the free-tier limit. Wait a minute and retry |
| `No .md/.txt/.pdf files found` | `data/` is empty or the path is wrong. Add files |
| Answer says "I don't know" for everything | You haven't run `ingest`, or `chroma_db/` was deleted. Run `python main.py ingest` |
| Odd or empty results after changing the embedding model | Re-run `ingest`. Old vectors were made by a different model |
| Slow first run | The embedding model is downloading once |

---

## 11. Privacy notes

- **Stays on your machine:** your files, the embeddings, and the Chroma database.
- **Sent to Groq over the internet:** your question and the few retrieved chunks for each question (not your whole document set).
- Don't index confidential material unless you are comfortable with that. For fully private use, you would need a locally hosted LLM instead.
- Free-tier terms and limits can change, so check Groq's current terms.

---

## 12. Ideas for extending the project

- **Conversation memory**: rewrite follow-up questions ("and what about carryover?") into standalone ones before retrieval.
- **Web UI**: add Streamlit, Gradio or FastAPI on top of `build_rag_chain()`.
- **Better retrieval**: hybrid search (keyword + vector), reranking, or multi-query retrieval.
- **Metadata filters**: restrict search by file, date or department.
- **Streaming answers**: use `chain.stream(...)` for token-by-token output.
- **Evaluation**: build a small question and expected-answer set and measure retrieval and answer quality.
- **Incremental ingestion**: only re-embed files that changed instead of rebuilding everything.
- **Other vector stores**: FAISS, Pinecone or pgvector expose the same `.as_retriever()` interface.

---

## 13. Glossary

| Term | Meaning |
|---|---|
| **RAG** | Retrieval-Augmented Generation: retrieve relevant text, then have an LLM answer from it |
| **LLM** | Large language model, the text generator |
| **Embedding** | A numeric vector representing the meaning of text |
| **Vector store** | A database for storing and searching embeddings |
| **Chunk** | A small piece of a document, the unit that is embedded and retrieved |
| **Top-k** | The number of chunks retrieved per question |
| **MMR** | Maximal Marginal Relevance: picks results that are relevant and diverse |
| **Hallucination** | When an LLM states something that sounds right but isn't supported by facts |
| **Context window** | The maximum amount of text an LLM can read in one request |
| **LCEL** | LangChain Expression Language: connecting components with `\|` |
| **Grounding** | Constraining the model's answer to supplied source text |
