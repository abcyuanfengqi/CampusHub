import request from '../utils/request'

// 收藏：ACTIVITY / SECONDHAND / LOST_FOUND
export const toggleFavorite = (targetType, targetId) => request.post(`/favorite/${targetType}/${targetId}`)
export const checkFavorite = (targetType, targetId) => request.get('/favorite/check', { params: { targetType, targetId } })
export const myFavorites = (targetType) => request.get('/favorite/mine', { params: { targetType } })