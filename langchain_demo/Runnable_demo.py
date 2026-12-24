from langchain_core.runnables import RunnableLambda, RunnablePassthrough, RunnableBranch

"""
Build a chain that takes "  langchain  ", removes the spaces, converts it to uppercase, 
and adds "!". The result should be "LANGCHAIN!".

"""
trim = RunnableLambda(lambda s: s.strip())
upper = RunnableLambda(lambda s: s.upper())
add = RunnableLambda(lambda s: s+"!")

chain = trim | upper | add
print(chain.invoke("  langchain  "))

# Now If I pass [" python ", " ai "] it will also return ["PYTHON!", "AI!"]
print(chain.batch([" python ", " ai "]))

# now create another chain where input of " langchain " should return {"original": "  langchain  ", "shouted": "LANGCHAIN!"}
pass_through_chain =(
    RunnableLambda(lambda x: {"original": x})
    | RunnablePassthrough.assign(
        shouted=RunnableLambda(lambda d: d["original"]) | chain
    )
)
print(pass_through_chain.invoke(" langchain "))

"""
Depending on input > 0 or < 0 print positive or negative , default is zero
 
"""
branch = RunnableBranch((lambda x : x > 0 , RunnableLambda(lambda  x : "Positive")),
                        (lambda x : x < 0 , RunnableLambda(lambda x : "Negative")),
                        RunnableLambda(lambda x : "Zero"))
print(branch.invoke(1))
print(branch.batch([-2, 0 , 1]))
