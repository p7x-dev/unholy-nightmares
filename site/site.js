const slides = [
  {src:"assets/bestiary.webp",alt:"Существа Unholy Nightmares",ru:"Существа в движении",en:"Creatures in motion",note:"MODELS · ANIMATIONS · VARIANTS"},
  {src:"assets/kraken.webp",alt:"Кракен Unholy Nightmares",ru:"Кракен: вход в глубине",en:"The Kraken: an entrance below",note:"ONE ENCOUNTER · A DUNGEON WITHIN"},
  {src:"assets/khalk-fire.gif",alt:"Кхалк выпускает пламя",ru:"Кхалк выпускает пламя",en:"Khalk lets the fire loose",note:"A CREATURE WITH ITS OWN MOTION"},
  {src:"assets/ignibus-fly.gif",alt:"Игнибис взмахивает крыльями",ru:"Игнибис в полёте",en:"Ignibus in flight",note:"BUILT AND ANIMATED FOR THE MOD"},
  {src:"assets/screenshots/showcase/kraken-storm-promo.png",alt:"Шторм, деревня и тень Кракена",ru:"Шторм над деревней Вайрана",en:"Storm over Vairan’s village",note:"PROMO ART · THE KRAKEN BELOW"},
  {src:"assets/screenshots/showcase/infernal-arena-promo.png",alt:"Инфернальная арена и босс",ru:"Арена Голгофы",en:"A Golgotha arena",note:"PROMO ART · THE INFERNAL TRIAL"},
  {src:"assets/screenshots/showcase/quiet-nightmare-promo.png",alt:"Святилище в измерении кошмара",ru:"Тихий кошмар",en:"A quiet nightmare",note:"PROMO ART · A WORLD BETWEEN DREAMS"}
];
let index=0;
let language="ru";
const image=document.querySelector("#slide-image");
const title=document.querySelector("#slide-title");
const count=document.querySelector("#slide-count");
const dots=document.querySelector("#gallery-dots");
function showSlide(next){
  index=(next+slides.length)%slides.length;
  const slide=slides[index];
  image.src=slide.src; image.alt=slide.alt;
  title.textContent=slide[language];
  document.querySelector("#slide-note").textContent=slide.note;
  count.textContent=`${String(index+1).padStart(2,"0")} / ${String(slides.length).padStart(2,"0")}`;
  [...dots.children].forEach((dot,i)=>dot.setAttribute("aria-current",String(i===index)));
}
slides.forEach((slide,i)=>{
  const dot=document.createElement("button");
  dot.type="button"; dot.setAttribute("aria-label",`Slide ${i+1}`);
  dot.addEventListener("click",()=>showSlide(i)); dots.append(dot);
});
document.querySelector("#previous").addEventListener("click",()=>showSlide(index-1));
document.querySelector("#next").addEventListener("click",()=>showSlide(index+1));
document.querySelector("#language").addEventListener("click",event=>{
  language=language==="ru"?"en":"ru";
  document.documentElement.lang=language;
  document.querySelectorAll("[data-ru][data-en]").forEach(node=>node.innerHTML=node.dataset[language]);
  event.currentTarget.textContent=language==="ru"?"EN":"RU";
  showSlide(index);
});
showSlide(0);
