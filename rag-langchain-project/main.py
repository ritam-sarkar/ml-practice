"""CLI entry point.

    python main.py ingest
    python main.py ask "What is the refund policy?"
    python main.py chat
"""
import argparse

from src.chain import build_rag_chain
from src.ingest import ingest


def print_result(result):
    print("\n" + result["answer"])
    print("\nSources:")
    for i, d in enumerate(result["docs"], start=1):
        print(f"  [{i}] {d.metadata.get('source')}")


def main():
    parser = argparse.ArgumentParser(description="RAG with LangChain")
    sub = parser.add_subparsers(dest="cmd", required=True)
    sub.add_parser("ingest", help="Index documents from ./data")
    ask = sub.add_parser("ask", help="Ask a single question")
    ask.add_argument("question")
    sub.add_parser("chat", help="Interactive Q&A loop")
    args = parser.parse_args()

    if args.cmd == "ingest":
        ingest()
        return

    chain = build_rag_chain()
    if args.cmd == "ask":
        print_result(chain.invoke(args.question))
    else:
        print("Type 'exit' to quit.")
        while (q := input("\nYou: ").strip()).lower() not in {"exit", "quit"}:
            if q:
                print_result(chain.invoke(q))


if __name__ == "__main__":
    main()
