
from dotenv import load_dotenv
from langchain_groq import ChatGroq
from langchain_core.prompts import ChatPromptTemplate
from langchain_core.output_parsers import StrOutputParser
from langchain_core.runnables import RunnableBranch, RunnablePassthrough

load_dotenv()

llm = ChatGroq(model="openai/gpt-oss-120b", temperature=0)  # or any chat model you have
parser = StrOutputParser()

"""
  +--------------------------+           
            | Parallel<sentiment>Input |           
            +--------------------------+           
                  ***            ***               
                **                  ***            
              **                       **          
+--------------------+                   **        
| ChatPromptTemplate |                    *        
+--------------------+                    *        
           *                              *        
           *                              *        
           *                              *        
     +----------+                         *        
     | ChatGroq |                         *        
     +----------+                         *        
           *                              *        
           *                              *        
           *                              *        
  +-----------------+             +-------------+  
  | StrOutputParser |             | Passthrough |  
  +-----------------+             +-------------+  
                  ***            ***               
                     **        **                  
                       **    **                    
            +---------------------------+          
            | Parallel<sentiment>Output |          
            +---------------------------+          
                          *                        
                          *                        
                          *                        
                     +--------+                    
                     | Branch |                    
                     +--------+                    
                          *                        
                          *                        
                          *                        
                  +--------------+                 
                  | BranchOutput |                 
                  +--------------+    
"""

# Step 1: find the sentiment
sentiment_chain = (
    ChatPromptTemplate.from_template(
        "Reply with one word only, positive or negative.\nText: {text}"
    )
    | llm
    | parser
)

# Step 2a: chain for positive text
positive_chain = (
    ChatPromptTemplate.from_template(
        "Write a short thank-you reply to this feedback: {text}"
    )
    | llm
    | parser
)

#print(sentiment_chain.invoke({"text": "The phone is amazing, I love the camera!"}))

# Step 2b: chain for negative text
negative_chain = (
    ChatPromptTemplate.from_template(
        "Write a short apology and offer help for this feedback: {text}"
    )
    | llm
    | parser
)

# Step 3: choose the chain
branch = RunnableBranch(
    (lambda x: "positive" in x["sentiment"].lower(), positive_chain),
    negative_chain,  # default
)

# Keep the original text and add the sentiment to it
full_chain = RunnablePassthrough.assign(sentiment=sentiment_chain) | branch

print(full_chain.invoke({"text": "The phone is amazing, I love the camera!"}))
print(full_chain.invoke({"text": "The battery dies in two hours. Very bad."}))

full_chain.get_graph().print_ascii()