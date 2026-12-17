import request from '../utils/request'

// {{Entity}} 接口封装
export const get{{Entity}} = (id) => request.get(`/{{module}}/${id}`)

export const create{{Entity}} = (data) => request.post('/{{module}}', data)

export const list{{Entity}} = (params) => request.get('/{{module}}', { params })
