"""Retrieval + generation, composed with LCEL."""
from langchain_chroma import Chroma
from langchain_core.output_parsers import StrOutputParser
from langchain_core.prompts import ChatPromptTemplate
from langchain_core.runnables import RunnableLambda, RunnableParallel, RunnablePassthrough
from langchain_community.embeddings import FastEmbedEmbeddings
from langchain_groq import ChatGroq

from . import config

SYSTEM_PROMPT = """You are a helpful assistant answering questions about the user's documents.
Use ONLY the context below. If the answer is not in the context, say you don't know.
Cite sources inline like [1], [2] using the numbers in the context.

Context:
{context}"""


def format_docs(docs) -> str:
    return "\n\n".join(
        f"[{i}] (source: {d.metadata.get('source', 'unknown')})\n{d.page_content}"
        for i, d in enumerate(docs, start=1)
    )


def build_rag_chain():
    vectorstore = Chroma(
        collection_name=config.COLLECTION,
        embedding_function=FastEmbedEmbeddings(model_name=config.EMBEDDING_MODEL),
        persist_directory=config.CHROMA_DIR,
    )
    retriever = vectorstore.as_retriever(
        search_type="mmr",  # diversifies results vs. plain similarity
        search_kwargs={"k": config.TOP_K, "fetch_k": 20},
    )

    prompt = ChatPromptTemplate.from_messages(
        [("system", SYSTEM_PROMPT), ("human", "{question}")]
    )
    llm = ChatGroq(model=config.CHAT_MODEL, temperature=0)

    generate = (
        RunnableLambda(lambda x: {"context": format_docs(x["docs"]), "question": x["question"]})
        | prompt
        | llm
        | StrOutputParser()
    )

    # Output: {"question": ..., "docs": [Document...], "answer": "..."}
    return RunnableParallel(docs=retriever, question=RunnablePassthrough()).assign(
        answer=generate
    )
