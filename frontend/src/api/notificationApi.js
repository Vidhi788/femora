import { apiFetch, API_BASE } from './http.js';
async function request(path='',method='GET',signal){const r=await apiFetch(`${API_BASE}/api/notifications${path}`,{method,signal});if(!r.ok)throw new Error('Unable to load or update notifications.');return r.status===204?null:r.json();}
export const notificationApi={list:(page=0,signal)=>request(`?page=${page}&size=20`,'GET',signal),count:signal=>request('/unread-count','GET',signal),read:id=>request(`/${id}/read`,'PATCH'),readAll:()=>request('/read-all','PATCH')};
