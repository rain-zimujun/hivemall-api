import os
from pymilvus import MilvusClient
from langchain_core.tools import tool
from langchain_core.runnables import RunnableConfig
from rag.embedding import embed_query

COLLECTION_NAME = "hivemall_knowledge"
MILVUS_URI = f"http://{os.getenv('MILVUS_HOST', 'localhost')}:{os.getenv('MILVUS_PORT', '19530')}"

_client: MilvusClient | None = None


def get_client() -> MilvusClient:
    global _client
    if _client is None:
        _client = MilvusClient(uri=MILVUS_URI)
    return _client


@tool
def rag_search(question: str, config: RunnableConfig) -> str:
    """查询商城政策、售后、支付、物流等知识库。当用户询问退换货、运费、发货时效、支付方式、账号问题等时使用此工具。"""
    try:
        client = get_client()
        vector = embed_query(question)
        results = client.search(
            collection_name=COLLECTION_NAME,
            data=[vector],
            limit=3,
            output_fields=["content", "category"],
            search_params={"metric_type": "COSINE", "params": {"ef": 64}},
        )
        hits = results[0]
        if not hits:
            return "知识库中未找到相关信息，请联系人工客服。"
        parts = [f"{i+1}. {hit['entity']['content']}" for i, hit in enumerate(hits)]
        return "\n\n".join(parts)
    except Exception as e:
        return f"知识库查询失败：{e}"
