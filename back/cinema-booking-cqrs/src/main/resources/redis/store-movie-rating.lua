local ratingsKey, summaryKey, topRatedMoviesKey = KEYS[1], KEYS[2], KEYS[3]
local movieId, customerId = ARGV[1], ARGV[2]
local stars, ratedAt = tonumber(ARGV[3]), tonumber(ARGV[4])

local storedRating = redis.call('HGET', ratingsKey, customerId)
if storedRating and cjson.decode(storedRating).ratedAt > ratedAt then
	return false
end
redis.call('HSET', ratingsKey, customerId, cjson.encode({ stars = stars, ratedAt = ratedAt }))

local ratings = redis.call('HVALS', ratingsKey)
local totalStars = 0
for index = 1, #ratings do
	totalStars = totalStars + cjson.decode(ratings[index]).stars
end
local averageStars = totalStars / #ratings

redis.call('SET', summaryKey, cjson.encode({
	movieId = tonumber(movieId), averageStars = averageStars, ratingCount = #ratings
}))
redis.call('ZADD', topRatedMoviesKey, averageStars, movieId)
return true
