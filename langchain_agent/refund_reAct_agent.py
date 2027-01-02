# pip install -U langchain-classic langchain-core langchain-groq langsmith
import os
from getpass import getpass

from langchain_classic.agents import AgentExecutor, create_react_agent
from langchain_core.tools import tool
from langchain_groq import ChatGroq
from langsmith import Client
from dotenv import load_dotenv
from langchain_core.prompts import PromptTemplate



load_dotenv(override=True)

# Made-up data, standing in for real systems
ORDERS = {"4521": {"item": "Headphones", "amount": 3000,
                   "shipped_days_ago": 12, "days_without_update": 9}}
APPROVED, REFUNDED = set(), set()


def clean(text: str) -> str:
    """ReAct passes tool input as raw text, so pull out the order ID."""
    parts = text.strip().strip("'\"`").split()
    return parts[0].strip("#'\"`.,") if parts else ""


def eligible(order: dict) -> bool:
    return order["days_without_update"] >= 7 and order["amount"] < 5000


@tool
def find_order(order_id: str) -> str:
    """Get order details. Input: the order ID only, e.g. 4521"""
    o = ORDERS.get(clean(order_id))
    if not o:
        return "Order not found."
    return f"{o['item']}, Rs {o['amount']}, shipped {o['shipped_days_ago']} days ago."


@tool
def track_shipment(order_id: str) -> str:
    """Track a shipment. Input: the order ID only."""
    o = ORDERS.get(clean(order_id))
    if not o:
        return "Order not found."
    return f"No tracking update for {o['days_without_update']} days."


@tool
def read_refund_policy(topic: str) -> str:
    """Read the refund policy. Input: any short topic, e.g. lost parcel"""
    return ("A parcel with no update for 7 or more days is lost. Refunds under "
            "Rs 5000 can be issued after the customer confirms.")


@tool
def confirm_refund_with_customer(order_id: str) -> str:
    """Ask the customer to approve a refund. Input: the order ID only."""
    oid = clean(order_id)
    o = ORDERS.get(oid)
    if not o or not eligible(o):
        return "This order is not eligible for an automatic refund."
    # HUMAN IN THE LOOP: the program blocks here until someone answers
    reply = input(f"\n[HUMAN] Your parcel appears lost. Refund Rs {o['amount']}? (yes/no): ")
    if reply.strip().lower() in ("yes", "y"):
        APPROVED.add(oid)
        return "Customer approved the refund."
    return "Customer declined the refund. Do not issue it."


@tool
def issue_refund(order_id: str) -> str:
    """Issue a refund. Only works after customer approval. Input: the order ID only."""
    oid = clean(order_id)
    if oid not in APPROVED:  # enforced by code, not by the prompt
        return "Blocked: the customer has not approved this refund."
    if oid in REFUNDED:
        return "Already refunded."
    REFUNDED.add(oid)
    return f"Refund of Rs {ORDERS[oid]['amount']} successful."


tools = [find_order, track_shipment, read_refund_policy,
         confirm_refund_with_customer, issue_refund]

# Public Hub prompts need this explicit opt-in. Read the printed prompt first.
#prompt = Client().pull_prompt("hwchase17/react", dangerously_pull_public_prompt=True)
prompt = PromptTemplate.from_template("""Answer the question using these tools:
{tools}

Use this format:
Question: the question to answer
Thought: what you need to do next
Action: one of [{tool_names}]
Action Input: the input to the action
Observation: the result of the action
... (Thought/Action/Action Input/Observation can repeat)
Thought: I now know the final answer
Final Answer: the answer to the question

Question: {input}
Thought:{agent_scratchpad}""")

print(prompt.template)

llm = ChatGroq(model="openai/gpt-oss-120b", temperature=0)

agent = create_react_agent(llm, tools, prompt)
executor = AgentExecutor(
    agent=agent,
    tools=tools,
    verbose=True,                    # shows Thought / Action / Observation
    handle_parsing_errors=True,      # retry if the model breaks the format
    max_iterations=10,               # stop runaway loops
    return_intermediate_steps=True,  # keep each AgentAction
)

result = executor.invoke(
    {"input": "My order #4521 hasn't arrived. Can I get a refund?"}
)

print("\n--- AgentAction history ---")
for action, observation in result["intermediate_steps"]:
    print(f"{action.tool}({action.tool_input!r}) -> {observation}")

# The output of AgentFinish
print("\nFinal answer:", result["output"])