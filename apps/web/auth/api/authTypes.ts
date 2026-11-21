export type LoginRequest = {
    email: string;
    password: string
}


export type AuthUser = {
  id: string;
  email: string;
  firstName: string | null;
  lastName: string | null;
};

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  user: AuthUser;
}

