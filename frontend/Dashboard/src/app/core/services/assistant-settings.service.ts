import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AssistantSettings } from '../models/assistant-settings.model';

@Injectable({ providedIn: 'root' })
export class AssistantSettingsService {
  private readonly url = `${environment.apiUrl}/settings/assistant`;

  constructor(private http: HttpClient) {}

  get(): Observable<AssistantSettings> {
    return this.http.get<AssistantSettings>(this.url);
  }

  update(settings: AssistantSettings): Observable<AssistantSettings> {
    return this.http.put<AssistantSettings>(this.url, settings);
  }
}
