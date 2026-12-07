from pydantic_settings import BaseSettings


class Settings(BaseSettings):
    server_name: str = "unifile-mcp"
    core_backend_url: str = "http://core-backend:8080"
    mcp_port: int = 8090
    mcp_host: str = "0.0.0.0"
    timeout_seconds: float = 30.0
    api_token: str = ""
    require_client_token: bool = False

    class Config:
        env_file = ".env"
        env_prefix = "MCP_"


settings = Settings()
