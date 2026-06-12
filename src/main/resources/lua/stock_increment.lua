-- 库存回补脚本（原子操作，取消订单时使用）
-- KEYS[1]: stock:goods:{goodsId}
-- ARGV[1]: 回补数量
-- 返回: 1-成功 -1-缓存未命中

local stock = redis.call('GET', KEYS[1])
if not stock then
    return -1
end
redis.call('INCRBY', KEYS[1], tonumber(ARGV[1]))
return 1
