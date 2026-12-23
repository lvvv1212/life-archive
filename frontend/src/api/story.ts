import request from './request'

export interface BookSummary {id:string;title:string;date:string}
export interface Book {
  id?:string
  title:string
  content:string
  mode:'manual'|'template'|'ai'
  sources:{id:number;title:string;photo?:string}[]
}
export interface Draft extends Pick<Book,'title'|'content'|'mode'> {ids:number[]}
export const generateStoryApi=(theme:string)=>request.post('/story/generate',{theme})
export const listBooks=()=>request.get('/books')
export const openBook=(id:string)=>request.get('/books/'+id)
export const deleteBook=(id:string)=>request.delete('/books/'+id)
export function saveBook(book:Book){
  const {title,content,mode,sources}=book
  const draft:Draft={title,content,mode,ids:sources.map(s=>s.id)}
  return request.post(book.id?'/books/'+book.id:'/books',draft)
}
