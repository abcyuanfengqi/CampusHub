import request from '../utils/request'

// 评论：ACTIVITY / SECONDHAND / CLUB_POST
export const getComments = (targetType, targetId) => request.get('/comment', { params: { targetType, targetId } })
export const addComment = (data) => request.post('/comment', data)
export const deleteComment = (id) => request.delete(`/comment/${id}`)