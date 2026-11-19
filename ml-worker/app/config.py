from pydantic_settings import BaseSettings


class Settings(BaseSettings):
    model_name: str = "clip-ViT-B-32"
    max_image_size_mb: int = 10
    timeout_seconds: int = 30
    log_level: str = "INFO"

    class Config:
        env_file = ".env"
        env_prefix = "ML_"


settings = Settings()
