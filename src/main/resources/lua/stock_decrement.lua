-- 库存扣减脚本（原子操作）
-- KEYS[1]: stock:goods:{goodsId}
-- ARGV[1]: 扣减数量
-- 返回: 1-成功 0-库存不足 -1-缓存未命中

local stock = redis.call('GET', KEYS[1])
if not stock then
    return -1
end
stock = tonumber(stock)
local num = tonumber(ARGV[1])
if stock < num then
    return 0
end
redis.call('DECRBY', KEYS[1], num)
return 1
