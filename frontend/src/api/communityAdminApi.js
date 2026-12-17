import {apiFetch, API_BASE} from './http.js';
async function request(path, method='GET', body, signal){
 const res=await apiFetch(`${API_BASE}/api/community${path}`,{method,signal,...(body===undefined?{}:{body:JSON.stringify(body)})});
 if(!res.ok) throw new Error(({400:'Check your input.',401:'Please sign in again.',403:'Permission denied. You cannot moderate your own content or report.',404:'Content no longer available.',409:'Already reviewed or changed. Refresh the queue.'})[res.status]||'Request failed. Please try again.');
 return res.json();
}
const paths={posts:'/admin/pending',comments:'/admin/comments/pending',reports:'/admin/reports'};
export const adminApi={
 list:(tab,page=0,status='PENDING',signal)=>request(`${paths[tab]}?page=${page}&size=10${tab==='reports'?`&status=${encodeURIComponent(status)}`:''}`,'GET',undefined,signal),
 moderate:(tab,id,action)=>request(`/admin/${tab}/${id}/${action}`,'PATCH'),
 publish:body=>request('/admin/official-posts','POST',body)
};
