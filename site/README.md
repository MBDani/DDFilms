# Web de DDFilms

Archivos estáticos de la web pública de DDFilms, desplegada en Netlify:
https://shimmering-puffpuff-0e63fa.netlify.app/ (política de privacidad en
[/privacy](https://shimmering-puffpuff-0e63fa.netlify.app/privacy)).

- `index.html` — landing y redirección de listas compartidas: si la URL trae
  `listID` y `listName`, redirige a la app con `myapp://lists/...`.
- `privacy.html` — política de privacidad enlazada desde Google Play.

## Despliegue

Opción recomendada: conectar el sitio de Netlify a este repositorio con
publish directory `site/`, para desplegar automáticamente al hacer push a
`master`. Alternativa: deploy manual en Netlify subiendo el contenido de
`site/` (Netlify Drop o zip).
