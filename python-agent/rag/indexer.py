"""
文档入库脚本 - 把 FAQ 和商品描述向量化存入 Milvus
运行方式：python rag/indexer.py
"""
import os
import sys
sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))

from dotenv import load_dotenv
load_dotenv()

from pymilvus import MilvusClient, DataType
from rag.embedding import embed_texts, EMBED_DIM

COLLECTION_NAME = "hivemall_knowledge"
MILVUS_URI = f"http://{os.getenv('MILVUS_HOST', 'localhost')}:{os.getenv('MILVUS_PORT', '19530')}"

# 知识库内容：FAQ + 政策 + 商品介绍
DOCUMENTS = [
    # 售后政策
    {"content": "退换货政策：自收货之日起7天内，商品未使用、包装完整可申请退货。退款将在审核通过后3-5个工作日原路退回。", "category": "policy"},
    {"content": "质量问题保修：电子产品享受1年质保，家电产品享受3年质保。人为损坏不在保修范围内。", "category": "policy"},
    {"content": "发货时效：普通商品下单后24小时内发货，节假日顺延。偏远地区可能需要额外2-3天。", "category": "policy"},
    {"content": "运费说明：订单满99元免运费，未满99元收取8元运费。偏远地区（新疆、西藏等）另加15元。", "category": "policy"},
    # 支付相关
    {"content": "支持的支付方式：支付宝、微信支付。支付成功后订单状态自动更新，无需人工确认。", "category": "payment"},
    {"content": "订单超时自动取消：下单后30分钟内未支付，订单自动取消，库存自动释放。取消后可重新下单。", "category": "payment"},
    {"content": "支付失败怎么办：请检查余额、支付密码是否正确，或尝试更换支付方式。如多次失败请联系客服。", "category": "payment"},
    # 账号相关
    {"content": "忘记密码：在登录页点击「忘记密码」，通过手机号验证后重置密码。", "category": "account"},
    {"content": "修改收货地址：在「我的 → 地址管理」中添加或修改收货地址。已下单的订单地址无法修改，请联系客服。", "category": "account"},
    # 商品相关
    {"content": "商品缺货：若商品显示库存不足，可先加入收藏，到货后会收到通知。", "category": "goods"},
    {"content": "如何查看商品真伪：所有商品均为正品行货，附有官方防伪标识。如有疑问可拨打品牌官方客服核验。", "category": "goods"},
    {"content": "商品描述不符：若收到商品与描述不符，请在签收后48小时内联系客服并提供照片，我们将优先处理。", "category": "goods"},
    # 物流相关
    {"content": "如何查询物流：在「我的 → 我的订单」中查看订单详情，点击物流信息可查看实时配送状态。", "category": "logistics"},
    {"content": "物流长时间未更新：若物流信息超过48小时未更新，请联系客服核查，我们会协助处理。", "category": "logistics"},
    {"content": "收货后发现损坏：请拍照留证，在签收后24小时内联系客服申请补发或退款。", "category": "logistics"},
]


def init_collection(client: MilvusClient):
    if client.has_collection(COLLECTION_NAME):
        print(f"Collection {COLLECTION_NAME} 已存在，跳过创建")
        return

    schema = client.create_schema(auto_id=True, enable_dynamic_field=False)
    schema.add_field("id", DataType.INT64, is_primary=True)
    schema.add_field("content", DataType.VARCHAR, max_length=2000)
    schema.add_field("category", DataType.VARCHAR, max_length=50)
    schema.add_field("vector", DataType.FLOAT_VECTOR, dim=EMBED_DIM)

    index_params = client.prepare_index_params()
    index_params.add_index("vector", metric_type="COSINE", index_type="HNSW", params={"M": 8, "efConstruction": 64})

    client.create_collection(COLLECTION_NAME, schema=schema, index_params=index_params)
    print(f"Collection {COLLECTION_NAME} 创建成功")


def index_documents(client: MilvusClient):
    texts = [doc["content"] for doc in DOCUMENTS]

    print(f"正在向量化 {len(texts)} 条文档...")
    vectors = embed_texts(texts)

    rows = [
        {"content": doc["content"], "category": doc["category"], "vector": vec}
        for doc, vec in zip(DOCUMENTS, vectors)
    ]

    client.insert(COLLECTION_NAME, rows)
    print(f"成功入库 {len(rows)} 条文档")


if __name__ == "__main__":
    client = MilvusClient(uri=MILVUS_URI)
    init_collection(client)
    index_documents(client)
    print(f"\n知识库建立完成，共 {client.query(COLLECTION_NAME, filter='', output_fields=['id'], limit=100).__len__()} 条记录")
    client.close()
