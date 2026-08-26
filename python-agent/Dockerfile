# 基础镜像：跟本地开发用的 Python 版本对齐（3.13）
FROM python:3.13-slim

WORKDIR /app

# 先只拷贝 requirements.txt 装依赖，源码变动不会让依赖层重新构建（利用 Docker 层缓存）
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY . .

EXPOSE 8001

CMD ["uvicorn", "main:app", "--host", "0.0.0.0", "--port", "8001"]
