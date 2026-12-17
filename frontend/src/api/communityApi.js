import { apiFetch, API_BASE } from './http.js';
async function request(path, method='GET', body, signal) {
  const res = await apiFetch(`${API_BASE}/api/community${path}`, {method, signal, ...(body === undefined ? {} : {body: JSON.stringify(body)})});
  if (!res.ok) {
    const messages = {400:'Please check your input.',401:'Please sign in again.',403:'You do not have permission.',404:'This content is no longer available.',409:'This action conflicts with an existing submission.'};
    if (path.endsWith('/report') && res.status===409) throw new Error('You already have an active report or this report was resolved. Check My reports.');
    if (path.endsWith('/report') && res.status===429) throw new Error('Please wait 24 hours after dismissal before reporting this content again.');
    throw new Error(messages[res.status] || 'Unable to complete the request. Please try again.');
  }
  return res.status === 204 ? null : res.json();
}
const query = (page, category='') => `?${new URLSearchParams({page:String(page),size:'10',...(category?{category}:{})})}`;
export const communityApi = {
  list: (tab,page,category,signal) => request((tab==='reports'?'/reports/mine':tab==='mine'?'/posts/mine':tab==='saved'?'/bookmarks':'/posts')+query(page,tab==='feed'?category:''),'GET',undefined,signal),
  create: body => request('/posts','POST',body),
  like: id => request(`/posts/${id}/like`,'POST'),
  bookmark: id => request(`/posts/${id}/bookmark`,'POST'),
  comments: (id,page,signal) => request(`/posts/${id}/comments${query(page)}`,'GET',undefined,signal),
  comment: (id,body) => request(`/posts/${id}/comments`,'POST',body),
  removeComment: id => request(`/comments/${id}`,'DELETE'),
  report: (type,id,body) => request(`/${type}/${id}/report`,'POST',body),
};
