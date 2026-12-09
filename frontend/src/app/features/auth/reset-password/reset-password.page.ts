import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import {
  AbstractControl,
  FormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  ValidatorFn,
  Validators,
} from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { AuthService } from '../../../core/auth/auth.service';

@Component({
  selector: 'app-reset-password-page',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './reset-password.page.html',
  styleUrl: '../../login/login.page.scss',
})
export class ResetPasswordPage {
  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthService);
  private readonly route = inject(ActivatedRoute);

  readonly token = signal(this.route.snapshot.queryParamMap.get('token')?.trim() ?? '');
  readonly cargando = signal(false);
  readonly exito = signal(false);
  readonly error = signal<string | null>(null);
  readonly mostrarPassword = signal(false);
  readonly mostrarConfirmacion = signal(false);

  private readonly coinciden: ValidatorFn = (grupo: AbstractControl): ValidationErrors | null => {
    const password = grupo.get('password')?.value ?? '';
    const confirmacion = grupo.get('confirmar')?.value ?? '';
    return password === confirmacion ? null : { noCoinciden: true };
  };

  readonly formulario = this.fb.nonNullable.group(
    {
      password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
      confirmar: ['', [Validators.required]],
    },
    { validators: this.coinciden },
  );

  constructor() {
    if (this.token()) {
      history.replaceState(null, '', '/restablecer');
    }
  }

  enviar(): void {
    if (!this.token() || this.formulario.invalid || this.cargando()) {
      this.formulario.markAllAsTouched();
      this.enfocarPrimerError();
      return;
    }

    this.cargando.set(true);
    this.error.set(null);

    this.auth.restablecerPassword(this.token(), this.formulario.getRawValue().password).subscribe({
      next: () => {
        this.cargando.set(false);
        this.exito.set(true);
      },
      error: (respuesta: HttpErrorResponse) => {
        this.cargando.set(false);
        this.error.set(this.mensajeDeError(respuesta));
      },
    });
  }

  private mensajeDeError(respuesta: HttpErrorResponse): string {
    if (respuesta.status === 429) {
      return 'Demasiadas solicitudes. Espera unos minutos e intenta de nuevo.';
    }
    if (respuesta.status === 400) {
      return 'El enlace venció o ya fue usado. Solicita uno nuevo.';
    }
    return 'No se pudo conectar con el servidor. Intenta de nuevo.';
  }

  private enfocarPrimerError(): void {
    const primero = this.formulario.controls.password.invalid ? 'password' : 'confirmar';
    document.getElementById(primero)?.focus();
  }
}
