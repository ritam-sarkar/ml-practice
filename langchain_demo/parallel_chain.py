from dotenv import load_dotenv
from langchain_core.output_parsers import StrOutputParser
from langchain_core.prompts import ChatPromptTemplate
from langchain_core.runnables import RunnableLambda, RunnableParallel
from langchain_groq import ChatGroq

load_dotenv()

llm = ChatGroq(model="openai/gpt-oss-120b", temperature=0)
parser = StrOutputParser()

"""
   +---------------------------+              
              | Parallel<notes,quiz>Input |              
              +---------------------------+              
                   **               **                   
                ***                   ***                
              **                         **              
+--------------------+            +--------------------+ 
| ChatPromptTemplate |            | ChatPromptTemplate | 
+--------------------+            +--------------------+ 
           *                                 *           
           *                                 *           
           *                                 *           
     +----------+                      +----------+      
     | ChatGroq |                      | ChatGroq |      
     +----------+                      +----------+      
           *                                 *           
           *                                 *           
           *                                 *           
  +-----------------+               +-----------------+  
  | StrOutputParser |               | StrOutputParser |  
  +-----------------+               +-----------------+  
                   **               **                   
                     ***         ***                     
                        **     **                        
             +----------------------------+              
             | Parallel<notes,quiz>Output |              
             +----------------------------+              
                            *                            
                            *                            
                            *                            
                 +--------------------+                  
                 | ChatPromptTemplate |                  
                 +--------------------+                  
                            *                            
                            *                            
                            *                            
                      +----------+                       
                      | ChatGroq |                       
                      +----------+                       
                            *                            
                            *                            
                            *                            
                  +-----------------+                    
                  | StrOutputParser |                    
                  +-----------------+                    
                            *                            
                            *                            
                            *                            
                +-----------------------+                
                | StrOutputParserOutput |                
                +-----------------------+ 

"""

# -- Branch 1 Create notes from big text
notes_prompt = ChatPromptTemplate.from_template("Create small simple note from the following text \n {text}")

# -- Branch 2 create quiz from the big text
quiz_prompt = ChatPromptTemplate.from_template("Create 5 multiple choice quiz questions with answers  from the following text \n {text}")

# -- Parallel chain run notes and quiz parallely
parallel_chain = RunnableParallel(
    notes=notes_prompt | llm | parser,
    quiz= quiz_prompt | llm | parser
)


# -- Merge parallel chain with merger chain

merge_prompt = ChatPromptTemplate.from_template(
    "Merge the following notes and quiz into a single, well formatted study document \n"
    "Notes : {notes} \n"
    "Quiz : {quiz}"
)
# -- Now from the output of parallel chain this merger chain will form a document

final_chain = parallel_chain | merge_prompt | llm | parser

## -- now it the time to run

big_text = """

Kernel ridge regression (KRR) [M2012] combines Ridge regression and classification (linear least squares with 
-norm regularization) with the kernel trick. It thus learns a linear function in the space induced by the respective kernel and the data. For non-linear kernels, this corresponds to a non-linear function in the original space.

The form of the model learned by KernelRidge is identical to support vector regression (SVR). However, different loss functions are used: KRR uses squared error loss while support vector regression uses 
-insensitive loss, both combined with 
 regularization. In contrast to SVR, fitting KernelRidge can be done in closed-form and is typically faster for medium-sized datasets. On the other hand, the learned model is non-sparse and thus slower than SVR, which learns a sparse model for 
, at prediction-time.

The following figure compares KernelRidge and SVR on an artificial dataset, which consists of a sinusoidal target function and strong 
noise added to every fifth datapoint. The learned model of KernelRidge and SVR is plotted, where both complexity/regularization and bandwidth of the RBF kernel have been optimized using grid-search. The learned functions are very similar; however, fitting KernelRidge is approximately seven times faster than fitting SVR (both with grid-search). However, prediction of 100,000 target values is more than three times faster with SVR since it has learned a sparse model using only approximately 1/3 of the 100 training datapoints as support vectors.

"""

#result = parallel_chain.invoke({"text": big_text})


result = final_chain.invoke({"text": big_text})
print(result)

#final_chain.get_graph().print_ascii()







