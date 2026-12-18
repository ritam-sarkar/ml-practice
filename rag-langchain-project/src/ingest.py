"""Load -> split -> embed -> store. Run this whenever your documents change."""
from langchain_chroma import Chroma
from langchain_community.document_loaders import DirectoryLoader, PyPDFLoader, TextLoader
from langchain_community.embeddings import FastEmbedEmbeddings
from langchain_text_splitters import RecursiveCharacterTextSplitter

from . import config


def load_documents():
    docs = []
    for glob, loader_cls, kwargs in [
        ("**/*.md", TextLoader, {"encoding": "utf-8"}),
        ("**/*.txt", TextLoader, {"encoding": "utf-8"}),
        ("**/*.pdf", PyPDFLoader, {}),
    ]:
        loader = DirectoryLoader(
            str(config.DATA_DIR),
            glob=glob,
            loader_cls=loader_cls,
            loader_kwargs=kwargs,
            show_progress=True,
        )
        docs.extend(loader.load())
    return docs


def split_documents(docs):
    splitter = RecursiveCharacterTextSplitter(
        chunk_size=config.CHUNK_SIZE,
        chunk_overlap=config.CHUNK_OVERLAP,
        add_start_index=True,
    )
    return splitter.split_documents(docs)


def ingest():
    docs = load_documents()
    if not docs:
        raise SystemExit(f"No .md/.txt/.pdf files found in {config.DATA_DIR}")
    chunks = split_documents(docs)
    print(f"Loaded {len(docs)} documents -> {len(chunks)} chunks")

    embeddings = FastEmbedEmbeddings(model_name=config.EMBEDDING_MODEL)

    # Rebuild from scratch so re-running doesn't create duplicates.
    Chroma(
        collection_name=config.COLLECTION,
        embedding_function=embeddings,
        persist_directory=config.CHROMA_DIR,
    ).delete_collection()

    Chroma.from_documents(
        chunks,
        embedding=embeddings,
        collection_name=config.COLLECTION,
        persist_directory=config.CHROMA_DIR,
    )
    print(f"Indexed into {config.CHROMA_DIR}")


if __name__ == "__main__":
    ingest()
