import { Component, computed, inject } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';

@Component({
  selector: 'app-proximamente-page',
  imports: [RouterLink],
  template: `
    <section class="pagina">
      <p class="eyebrow">{{ numero() }} · Módulo</p>
      <h1>{{ titulo() }}</h1>
      <p class="descripcion">{{ descripcion() }}</p>

      <div class="tarjeta nota">
        <p class="nota-titulo">En preparación</p>
        <p>
          Este módulo se construye sobre la misma base de autenticación, permisos y
          auditoría que ya está operativa. Mientras tanto, puedes gestionar usuarios o
          volver al panel.
        </p>
        <div class="acciones">
          <a class="btn btn-primary" routerLink="/panel">Volver al panel</a>
          <a class="btn btn-secondary" routerLink="/usuarios">Gestionar usuarios</a>
        </div>
      </div>
    </section>
  `,
  styles: `
    .pagina {
      max-width: 720px;
      display: grid;
      gap: 1rem;
    }

    h1 {
      font-size: clamp(2rem, 5vw, 3rem);
      margin: 0.25rem 0 0;
    }

    .descripcion {
      margin: 0;
      color: var(--ink-soft);
      max-width: 56ch;
      font-size: 15px;
    }

    .nota {
      margin-top: 0.75rem;
      padding: 1.35rem;
      border-style: dashed;
      display: grid;
      gap: 0.75rem;
    }

    .nota-titulo {
      margin: 0;
      font-family: var(--font-mono);
      font-size: 11px;
      letter-spacing: 0.14em;
      text-transform: uppercase;
      color: var(--copper-strong);
    }

    .nota p {
      margin: 0;
      color: var(--ink-soft);
      font-size: 13.5px;
      max-width: 58ch;
    }

    .acciones {
      display: flex;
      gap: 0.6rem;
      flex-wrap: wrap;
      margin-top: 0.25rem;
    }
  `,
})
export class ProximamentePage {
  private readonly route = inject(ActivatedRoute);

  readonly titulo = computed(() => (this.route.snapshot.data['titulo'] as string) ?? 'Módulo');
  readonly descripcion = computed(
    () =>
      (this.route.snapshot.data['descripcion'] as string) ??
      'Este módulo forma parte de la plataforma integrada.',
  );
  readonly numero = computed(() => (this.route.snapshot.data['numero'] as string) ?? '—');
}
